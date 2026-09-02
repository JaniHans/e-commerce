package backend.service.cart;

import backend.config.CartProperties;
import backend.dto.cart.AddCartItemRequest;
import backend.dto.cart.CartItemResponse;
import backend.dto.cart.CartResponse;
import backend.dto.cart.UpdateCartItemRequest;
import backend.entity.Cart;
import backend.entity.CartItem;
import backend.entity.Order;
import backend.entity.OrderItem;
import backend.entity.Product;
import backend.entity.User;
import backend.exception.InsufficientStockException;
import backend.exception.ResourceNotFoundException;
import backend.repository.CartItemRepository;
import backend.repository.CartRepository;
import backend.repository.ProductRepository;
import backend.repository.UserRepository;
import backend.security.AuthenticatedUserIdResolver;
import backend.service.product.ProductImageStorageService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Resolves guest or persistent carts, mutates line items, and computes totals.
 */
@Slf4j
@Service
public class CartService {

    static final String GUEST_CART_EXPIRED =
            "Your previous guest cart expired. A new empty cart was started.";

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final ProductImageStorageService productImageStorageService;
    private final CartGuestCookieService cartGuestCookieService;
    private final CartProperties cartProperties;
    private final AuthenticatedUserIdResolver authenticatedUserIdResolver;
    private final CartMergeService cartMergeService;
    private final CartRecommendationService cartRecommendationService;

    public CartService(
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            ProductRepository productRepository,
            UserRepository userRepository,
            ProductImageStorageService productImageStorageService,
            CartGuestCookieService cartGuestCookieService,
            CartProperties cartProperties,
            AuthenticatedUserIdResolver authenticatedUserIdResolver,
            CartMergeService cartMergeService,
            CartRecommendationService cartRecommendationService) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.productImageStorageService = productImageStorageService;
        this.cartGuestCookieService = cartGuestCookieService;
        this.cartProperties = cartProperties;
        this.authenticatedUserIdResolver = authenticatedUserIdResolver;
        this.cartMergeService = cartMergeService;
        this.cartRecommendationService = cartRecommendationService;
    }

    @Transactional
    public CartResponse getCart(HttpServletRequest request, HttpServletResponse response) {
        CartResolution resolution = resolveCart(request, response);
        return toResponse(resolution.cart(), resolution.warnings());
    }

    @Transactional
    public CartResponse addItem(
            AddCartItemRequest body,
            HttpServletRequest request,
            HttpServletResponse response) {
        CartResolution resolution = resolveCart(request, response);
        Cart cart = resolution.cart();

        BigInteger productId = new BigInteger(body.productId());
        Product product = productRepository.findById(productId)
                .filter(found -> found.getDeletedAt() == null)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));

        Instant now = Instant.now();
        Optional<CartItem> existing = cartItemRepository.findByCart_IdAndProduct_Id(cart.getId(), productId);
        long nextQuantity = existing.map(item -> item.getQuantity() + body.quantity())
                .orElse(body.quantity().longValue());
        StockQuantityGuard.requireAvailable(product, nextQuantity);
        if (existing.isPresent()) {
            CartItem item = existing.get();
            item.setQuantity(item.getQuantity() + body.quantity());
            item.setUnitPriceAtPurchase(product.getPrice());
            item.setName(product.getName());
            item.setUpdatedAt(now);
        } else {
            CartItem item = new CartItem();
            item.setCart(cart);
            item.setProduct(product);
            item.setName(product.getName());
            item.setQuantity(body.quantity());
            item.setUnitPriceAtPurchase(product.getPrice());
            item.setCreatedAt(now);
            item.setUpdatedAt(now);
            cart.getCartItems().add(item);
        }
        cart.setUpdatedAt(now);
        touchGuestExpiry(cart, now);
        return toResponse(cartRepository.save(cart), resolution.warnings());
    }

    @Transactional
    public CartResponse updateItemQuantity(
            BigInteger cartItemId,
            UpdateCartItemRequest body,
            HttpServletRequest request,
            HttpServletResponse response) {
        CartResolution resolution = resolveCart(request, response);
        Cart cart = resolution.cart();
        CartItem item = cartItemRepository.findByIdAndCart_Id(cartItemId, cart.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found"));
        if (item.getProduct() != null) {
            StockQuantityGuard.requireAvailable(item.getProduct(), body.quantity());
        }

        Instant now = Instant.now();
        item.setQuantity(body.quantity());
        item.setUpdatedAt(now);
        if (item.getProduct() != null && item.getProduct().getDeletedAt() == null) {
            item.setUnitPriceAtPurchase(item.getProduct().getPrice());
            item.setName(item.getProduct().getName());
        }
        cart.setUpdatedAt(now);
        touchGuestExpiry(cart, now);
        return toResponse(cartRepository.save(cart), resolution.warnings());
    }

    @Transactional
    public void removeItem(
            BigInteger cartItemId,
            HttpServletRequest request,
            HttpServletResponse response) {
        CartResolution resolution = resolveCart(request, response);
        Cart cart = resolution.cart();
        CartItem item = cartItemRepository.findByIdAndCart_Id(cartItemId, cart.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found"));
        cart.getCartItems().remove(item);
        Instant now = Instant.now();
        cart.setUpdatedAt(now);
        touchGuestExpiry(cart, now);
        cartRepository.save(cart);
    }

    /**
     * Resolves the caller's cart without wrapping it as a response DTO.
     */
    @Transactional
    public Cart requireCart(HttpServletRequest request, HttpServletResponse response) {
        return resolveCart(request, response).cart();
    }

    /**
     * Locks the caller's cart row and reloads line items so a second checkout
     * cannot snapshot the same lines after the first hold commits.
     */
    @Transactional
    public Cart requireLockedCart(HttpServletRequest request, HttpServletResponse response) {
        Cart cart = resolveCart(request, response).cart();
        if (cart.getId() == null) {
            return cart;
        }
        Cart locked = cartRepository.findByIdForUpdate(cart.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Cart not found"));
        initializeCartGraph(locked);
        return locked;
    }

    /**
     * Puts order lines back on the owner's cart after a terminal payment cancel.
     * Guest restore uses {@code order.guestCartToken} and does not need HTTP.
     */
    @Transactional
    public void restoreOrderItems(Order order) {
        if (order == null || order.getOrderItems() == null || order.getOrderItems().isEmpty()) {
            return;
        }
        Cart cart = resolveRestoreCart(order);
        if (cart == null) {
            log.info("Cart restore skipped [orderId={}]", order.getId());
            return;
        }
        Instant now = Instant.now();
        for (OrderItem line : order.getOrderItems()) {
            restoreLine(cart, line, now, order.getId());
        }
        cart.setUpdatedAt(now);
        touchGuestExpiry(cart, now);
        cartRepository.save(cart);
        log.info("Cart restored after cancelled payment [orderId={}, cartId={}]", order.getId(), cart.getId());
    }

    private void restoreLine(Cart cart, OrderItem line, Instant now, BigInteger orderId) {
        Product product = line.getProduct();
        if (product == null || product.getId() == null || product.getDeletedAt() != null) {
            return;
        }
        long addQty = line.getQuantity();
        if (addQty <= 0) {
            return;
        }
        Optional<CartItem> existing = cartItemRepository.findByCart_IdAndProduct_Id(cart.getId(), product.getId());
        long nextQuantity = existing.map(item -> item.getQuantity() + addQty).orElse(addQty);
        try {
            StockQuantityGuard.requireAvailable(product, nextQuantity);
        } catch (InsufficientStockException exception) {
            log.warn("Cart line restore skipped; stock [orderId={}, productId={}]", orderId, product.getId());
            return;
        }
        if (existing.isPresent()) {
            CartItem item = existing.get();
            item.setQuantity(nextQuantity);
            item.setUpdatedAt(now);
            if (product.getPrice() != null) {
                item.setUnitPriceAtPurchase(product.getPrice());
            }
            if (product.getName() != null) {
                item.setName(product.getName());
            }
            return;
        }
        CartItem item = new CartItem();
        item.setCart(cart);
        item.setProduct(product);
        item.setName(line.getName() != null ? line.getName() : product.getName());
        item.setQuantity(addQty);
        item.setUnitPriceAtPurchase(
                product.getPrice() != null ? product.getPrice() : line.getUnitPriceAtPurchase());
        item.setCreatedAt(now);
        item.setUpdatedAt(now);
        cart.getCartItems().add(item);
    }

    private Cart resolveRestoreCart(Order order) {
        if (order.getUser() != null && order.getUser().getId() != null) {
            return cartRepository.findByUser_Id(order.getUser().getId())
                    .orElseGet(() -> createUserCart(order.getUser().getId()));
        }
        UUID guestToken = order.getGuestCartToken();
        if (guestToken == null) {
            return null;
        }
        return cartRepository.findByGuestToken(guestToken)
                .orElseGet(() -> createGuestCart(guestToken));
    }

    private static void initializeCartGraph(Cart cart) {
        List<CartItem> items = cart.getCartItems();
        if (items == null) {
            return;
        }
        for (CartItem item : items) {
            if (item.getProduct() != null) {
                item.getProduct().getId();
                if (item.getProduct().getCategory() != null) {
                    item.getProduct().getCategory().getId();
                }
            }
        }
    }

    /**
     * Removes every line after a successful checkout. Does not delete the cart row.
     */
    @Transactional
    public void clearLineItems(Cart cart) {
        Instant now = Instant.now();
        cart.getCartItems().clear();
        cart.setUpdatedAt(now);
        touchGuestExpiry(cart, now);
        cartRepository.save(cart);
    }

    private CartResolution resolveCart(HttpServletRequest request, HttpServletResponse response) {
        Optional<UUID> userId = authenticatedUserIdResolver.findCurrentUserId();
        Optional<UUID> guestToken = cartGuestCookieService.resolveGuestToken(request);
        List<String> warnings = new ArrayList<>();

        if (userId.isPresent()) {
            Cart userCart = cartRepository.findByUser_Id(userId.get())
                    .orElseGet(() -> createUserCart(userId.get()));
            if (guestToken.isPresent()) {
                warnings.addAll(cartMergeService.mergeGuestIntoUserCart(userCart, guestToken.get()));
                cartGuestCookieService.clearGuestCookie(response);
            }
            return new CartResolution(userCart, warnings);
        }

        if (guestToken.isPresent()) {
            Optional<Cart> existingGuest = cartRepository.findByGuestToken(guestToken.get())
                    .filter(cart -> cart.getExpiresAt() == null || cart.getExpiresAt().isAfter(Instant.now()));
            if (existingGuest.isPresent()) {
                cartGuestCookieService.writeGuestCookie(guestToken.get(), response);
                return new CartResolution(existingGuest.get(), warnings);
            }
            cartRepository.findByGuestToken(guestToken.get()).ifPresent(cartRepository::delete);
            Cart renewed = createGuestCart(guestToken.get());
            cartGuestCookieService.writeGuestCookie(guestToken.get(), response);
            warnings.add(GUEST_CART_EXPIRED);
            return new CartResolution(renewed, warnings);
        }

        UUID newGuestToken = UUID.randomUUID();
        Cart guestCart = createGuestCart(newGuestToken);
        cartGuestCookieService.writeGuestCookie(newGuestToken, response);
        return new CartResolution(guestCart, warnings);
    }

    private Cart createUserCart(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Instant now = Instant.now();
        Cart cart = new Cart();
        cart.setUser(user);
        cart.setCreatedAt(now);
        cart.setUpdatedAt(now);
        return cartRepository.save(cart);
    }

    private Cart createGuestCart(UUID guestToken) {
        Instant now = Instant.now();
        Cart cart = new Cart();
        cart.setGuestToken(guestToken);
        cart.setCreatedAt(now);
        cart.setUpdatedAt(now);
        cart.setExpiresAt(now.plusSeconds(DurationDays.seconds(cartProperties.getGuestTtlDays())));
        log.info("Guest token with id: {}, written into the CART table ", guestToken);
        return cartRepository.save(cart);
    }

    private void touchGuestExpiry(Cart cart, Instant now) {
        if (cart.getGuestToken() != null) {
            cart.setExpiresAt(now.plusSeconds(DurationDays.seconds(cartProperties.getGuestTtlDays())));
        }
    }

    public CartResponse toResponse(Cart cart) {
        return toResponse(cart, List.of());
    }

    private CartResponse toResponse(Cart cart, List<String> warnings) {
        List<CartItemResponse> items = cart.getCartItems().stream()
                .map(this::toItemResponse)
                .toList();
        BigDecimal subtotal = items.stream()
                .map(CartItemResponse::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CartResponse(
                cart.getId(),
                items,
                subtotal,
                warnings,
                cartRecommendationService.recommend(cart)
        );
    }

    private CartItemResponse toItemResponse(CartItem item) {
        Product product = item.getProduct();
        BigDecimal unitPrice = product != null && product.getPrice() != null
                ? product.getPrice()
                : (item.getUnitPriceAtPurchase() != null ? item.getUnitPriceAtPurchase() : BigDecimal.ZERO);
        String productName = product != null && product.getName() != null
                ? product.getName()
                : item.getName();
        BigInteger productId = product != null ? product.getId() : null;
        String imageUrl = product != null
                ? productImageStorageService.buildPublicUrl(product.getImageObjectKey())
                : null;
        Map<String, String> imageVariants = product != null
                ? productImageStorageService.buildVariantUrls(product.getImageObjectKey())
                : Map.of();
        BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(item.getQuantity()));
        return new CartItemResponse(
                item.getId(),
                productId,
                productName,
                (int) item.getQuantity(),
                unitPrice,
                lineTotal,
                imageUrl,
                imageVariants
        );
    }

    private record CartResolution(Cart cart, List<String> warnings) {
    }

    private static final class DurationDays {
        private static long seconds(int days) {
            return days * 24L * 60L * 60L;
        }
    }
}
