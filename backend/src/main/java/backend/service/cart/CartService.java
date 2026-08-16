package backend.service.cart;

import backend.config.CartProperties;
import backend.dto.cart.AddCartItemRequest;
import backend.dto.cart.CartItemResponse;
import backend.dto.cart.CartResponse;
import backend.dto.cart.UpdateCartItemRequest;
import backend.entity.Cart;
import backend.entity.CartItem;
import backend.entity.Product;
import backend.entity.User;
import backend.exception.ResourceNotFoundException;
import backend.repository.CartItemRepository;
import backend.repository.CartRepository;
import backend.repository.ProductRepository;
import backend.repository.UserRepository;
import backend.service.product.ProductImageStorageService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Resolves guest or persistent carts, mutates line items, and computes totals.
 */
@Slf4j
@Service
public class CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final ProductImageStorageService productImageStorageService;
    private final CartGuestCookieService cartGuestCookieService;
    private final CartProperties cartProperties;

    public CartService(
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            ProductRepository productRepository,
            UserRepository userRepository,
            ProductImageStorageService productImageStorageService,
            CartGuestCookieService cartGuestCookieService,
            CartProperties cartProperties) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.productImageStorageService = productImageStorageService;
        this.cartGuestCookieService = cartGuestCookieService;
        this.cartProperties = cartProperties;
    }

    @Transactional
    public CartResponse getCart(HttpServletRequest request, HttpServletResponse response) {
        CartResolution resolution = resolveCart(request, response);
        return toResponse(resolution.cart());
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
        return toResponse(cartRepository.save(cart));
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

        Instant now = Instant.now();
        item.setQuantity(body.quantity());
        item.setUpdatedAt(now);
        if (item.getProduct() != null && item.getProduct().getDeletedAt() == null) {
            item.setUnitPriceAtPurchase(item.getProduct().getPrice());
            item.setName(item.getProduct().getName());
        }
        cart.setUpdatedAt(now);
        touchGuestExpiry(cart, now);
        return toResponse(cartRepository.save(cart));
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

    private CartResolution resolveCart(HttpServletRequest request, HttpServletResponse response) {
        Optional<UUID> userId = currentUserId();
        Optional<UUID> guestToken = cartGuestCookieService.resolveGuestToken(request);

        if (userId.isPresent()) {
            Cart userCart = cartRepository.findByUser_Id(userId.get())
                    .orElseGet(() -> createUserCart(userId.get()));
            if (guestToken.isPresent()) {

                mergeGuestIntoUserCart(userCart, guestToken.get());
                cartGuestCookieService.clearGuestCookie(response);
            }
            return new CartResolution(userCart, false);
        }

        if (guestToken.isPresent()) {
            Optional<Cart> existingGuest = cartRepository.findByGuestToken(guestToken.get())
                    .filter(cart -> cart.getExpiresAt() == null || cart.getExpiresAt().isAfter(Instant.now()));
            if (existingGuest.isPresent()) {
                cartGuestCookieService.writeGuestCookie(guestToken.get(), response);
                return new CartResolution(existingGuest.get(), true);
            }
            cartRepository.findByGuestToken(guestToken.get()).ifPresent(cartRepository::delete);
            Cart renewed = createGuestCart(guestToken.get());
            cartGuestCookieService.writeGuestCookie(guestToken.get(), response);
            return new CartResolution(renewed, true);
        }

        UUID newGuestToken = UUID.randomUUID();
        Cart guestCart = createGuestCart(newGuestToken);
        cartGuestCookieService.writeGuestCookie(newGuestToken, response);
        return new CartResolution(guestCart, true);
    }

    private void mergeGuestIntoUserCart(Cart userCart, UUID guestToken) {
        Optional<Cart> guestCartOpt = cartRepository.findByGuestToken(guestToken);
        if (guestCartOpt.isEmpty()) {
            return;
        }
        Cart guestCart = guestCartOpt.get();
        Instant now = Instant.now();
        List<CartItem> guestItems = new ArrayList<>(guestCart.getCartItems());
        for (CartItem guestItem : guestItems) {
            Product product = guestItem.getProduct();
            if (product == null || product.getId() == null) {
                continue;
            }
            Optional<CartItem> existing = userCart.getCartItems().stream()
                    .filter(item -> item.getProduct() != null
                            && product.getId().equals(item.getProduct().getId()))
                    .findFirst();
            if (existing.isPresent()) {
                CartItem userItem = existing.get();
                userItem.setQuantity(userItem.getQuantity() + guestItem.getQuantity());
                userItem.setUpdatedAt(now);
                if (product.getDeletedAt() == null) {
                    userItem.setUnitPriceAtPurchase(product.getPrice());
                    userItem.setName(product.getName());
                }
            } else {
                CartItem moved = new CartItem();
                moved.setCart(userCart);
                moved.setProduct(product);
                moved.setName(guestItem.getName());
                moved.setQuantity(guestItem.getQuantity());
                moved.setUnitPriceAtPurchase(guestItem.getUnitPriceAtPurchase());
                moved.setCreatedAt(now);
                moved.setUpdatedAt(now);
                userCart.getCartItems().add(moved);
            }
        }
        guestCart.getCartItems().clear();
        cartRepository.delete(guestCart);
        userCart.setUpdatedAt(now);
        cartRepository.save(userCart);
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

    private Optional<UUID> currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return Optional.empty();
        }
        String subject = null;
        if (authentication instanceof org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken jwtAuth) {
            subject = jwtAuth.getToken().getSubject();
        } else if (authentication.isAuthenticated() && authentication.getPrincipal() instanceof Jwt jwt) {
            subject = jwt.getSubject();
        }
        if (subject == null || subject.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(subject));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    private CartResponse toResponse(Cart cart) {
        List<CartItemResponse> items = cart.getCartItems().stream()
                .map(this::toItemResponse)
                .toList();
        BigDecimal subtotal = items.stream()
                .map(CartItemResponse::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CartResponse(cart.getId(), items, subtotal);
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
        BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(item.getQuantity()));
        return new CartItemResponse(
                item.getId(),
                productId,
                productName,
                (int) item.getQuantity(),
                unitPrice,
                lineTotal,
                imageUrl
        );
    }

    private record CartResolution(Cart cart, boolean guest) {
    }

    private static final class DurationDays {
        private static long seconds(int days) {
            return days * 24L * 60L * 60L;
        }
    }
}
