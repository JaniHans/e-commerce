package backend.service.cart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.config.CartProperties;
import backend.dto.cart.AddCartItemRequest;
import backend.dto.cart.CartResponse;
import backend.dto.cart.UpdateCartItemRequest;
import backend.entity.Cart;
import backend.entity.CartItem;
import backend.entity.Order;
import backend.entity.OrderItem;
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
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    @Mock
    private CartRepository cartRepository;
    @Mock
    private CartItemRepository cartItemRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ProductImageStorageService productImageStorageService;
    @Mock
    private CartGuestCookieService cartGuestCookieService;
    @Mock
    private CartRecommendationService cartRecommendationService;
    @Mock
    private HttpServletRequest request;
    @Mock
    private HttpServletResponse response;

    private CartService cartService;
    private CartProperties cartProperties;

    @BeforeEach
    void setUp() {
        cartProperties = new CartProperties();
        cartProperties.setGuestCookieName("test-guest-cart");
        cartProperties.setGuestTtlDays(14);
        cartProperties.setGuestCookieSecure(false);
        cartService = new CartService(
                cartRepository,
                cartItemRepository,
                productRepository,
                userRepository,
                productImageStorageService,
                cartGuestCookieService,
                cartProperties,
                new backend.security.AuthenticatedUserIdResolver(),
                new CartMergeService(cartRepository),
                cartRecommendationService
        );
        org.mockito.Mockito.lenient().when(cartRecommendationService.recommend(any()))
                .thenReturn(java.util.List.of());
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void addItemComputesLineTotalAndSubtotal() {
        UUID guestToken = UUID.randomUUID();
        Cart cart = guestCart(BigInteger.ONE, guestToken);
        Product product = product(BigInteger.TEN, "Mug", "9.50", "mugs/1.jpg");

        when(cartGuestCookieService.resolveGuestToken(request)).thenReturn(Optional.of(guestToken));
        when(cartRepository.findByGuestToken(guestToken)).thenReturn(Optional.of(cart));
        when(productRepository.findById(BigInteger.TEN)).thenReturn(Optional.of(product));
        when(cartItemRepository.findByCart_IdAndProduct_Id(BigInteger.ONE, BigInteger.TEN))
                .thenReturn(Optional.empty());
        when(cartRepository.save(any(Cart.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(productImageStorageService.buildPublicUrl("mugs/1.jpg"))
                .thenReturn("https://cdn.example/mugs/1.jpg");

        CartResponse result = cartService.addItem(
                new AddCartItemRequest("10", 2),
                request,
                response
        );

        assertThat(result.items()).hasSize(1);
        assertThat(result.items().getFirst().lineTotal()).isEqualByComparingTo("19.00");
        assertThat(result.subtotal()).isEqualByComparingTo("19.00");
        assertThat(result.items().getFirst().imageUrl()).isEqualTo("https://cdn.example/mugs/1.jpg");
    }

    @Test
    void updateQuantityRecalculatesTotals() {
        UUID guestToken = UUID.randomUUID();
        Cart cart = guestCart(BigInteger.ONE, guestToken);
        Product product = product(BigInteger.TEN, "Mug", "5.00", null);
        CartItem item = cartItem(BigInteger.valueOf(5), cart, product, 1);

        when(cartGuestCookieService.resolveGuestToken(request)).thenReturn(Optional.of(guestToken));
        when(cartRepository.findByGuestToken(guestToken)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findByIdAndCart_Id(BigInteger.valueOf(5), BigInteger.ONE))
                .thenReturn(Optional.of(item));
        when(cartRepository.save(any(Cart.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(productImageStorageService.buildPublicUrl(null)).thenReturn(null);

        CartResponse result = cartService.updateItemQuantity(
                BigInteger.valueOf(5),
                new UpdateCartItemRequest(4),
                request,
                response
        );

        assertThat(item.getQuantity()).isEqualTo(4);
        assertThat(result.subtotal()).isEqualByComparingTo("20.00");
    }

    @Test
    void removeItemDeletesOwnedLine() {
        UUID guestToken = UUID.randomUUID();
        Cart cart = guestCart(BigInteger.ONE, guestToken);
        Product product = product(BigInteger.TEN, "Mug", "5.00", null);
        CartItem item = cartItem(BigInteger.valueOf(5), cart, product, 2);

        when(cartGuestCookieService.resolveGuestToken(request)).thenReturn(Optional.of(guestToken));
        when(cartRepository.findByGuestToken(guestToken)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findByIdAndCart_Id(BigInteger.valueOf(5), BigInteger.ONE))
                .thenReturn(Optional.of(item));
        when(cartRepository.save(any(Cart.class))).thenAnswer(invocation -> invocation.getArgument(0));

        cartService.removeItem(BigInteger.valueOf(5), request, response);

        assertThat(cart.getCartItems()).isEmpty();
        verify(cartRepository).save(cart);
    }

    @Test
    void removeForeignItemReturnsNotFound() {
        UUID guestToken = UUID.randomUUID();
        Cart cart = guestCart(BigInteger.ONE, guestToken);

        when(cartGuestCookieService.resolveGuestToken(request)).thenReturn(Optional.of(guestToken));
        when(cartRepository.findByGuestToken(guestToken)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findByIdAndCart_Id(BigInteger.valueOf(99), BigInteger.ONE))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.removeItem(BigInteger.valueOf(99), request, response))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Cart item not found");
        verify(cartRepository, never()).save(any());
    }

    @Test
    void mergeGuestIntoUserCartSumsMatchingProducts() {
        UUID userId = UUID.randomUUID();
        UUID guestToken = UUID.randomUUID();
        authenticate(userId);

        User user = new User();
        user.setId(userId);
        Cart userCart = userCart(BigInteger.ONE, user);
        Cart guestCartEntity = guestCart(BigInteger.TWO, guestToken);

        Product shared = product(BigInteger.TEN, "Mug", "4.00", null);
        Product onlyGuest = product(BigInteger.valueOf(11), "Plate", "6.00", null);

        CartItem userLine = cartItem(BigInteger.valueOf(20), userCart, shared, 1);
        cartItem(BigInteger.valueOf(21), guestCartEntity, shared, 3);
        cartItem(BigInteger.valueOf(22), guestCartEntity, onlyGuest, 2);

        when(cartGuestCookieService.resolveGuestToken(request)).thenReturn(Optional.of(guestToken));
        when(cartRepository.findByUser_Id(userId)).thenReturn(Optional.of(userCart));
        when(cartRepository.findByGuestToken(guestToken)).thenReturn(Optional.of(guestCartEntity));
        when(cartRepository.save(any(Cart.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(productImageStorageService.buildPublicUrl(null)).thenReturn(null);

        CartResponse result = cartService.getCart(request, response);

        assertThat(userLine.getQuantity()).isEqualTo(4);
        assertThat(userCart.getCartItems()).hasSize(2);
        assertThat(result.subtotal()).isEqualByComparingTo("28.00");
        verify(cartRepository).delete(guestCartEntity);
        verify(cartGuestCookieService).clearGuestCookie(response);
    }

    @Test
    void getCartUsesAuthenticatedUserCart() {
        UUID userId = UUID.randomUUID();
        authenticate(userId);

        User user = new User();
        user.setId(userId);
        Cart userCart = userCart(BigInteger.ONE, user);
        Product product = product(BigInteger.TEN, "Mug", "4.00", null);
        cartItem(BigInteger.valueOf(20), userCart, product, 2);

        when(cartGuestCookieService.resolveGuestToken(request)).thenReturn(Optional.empty());
        when(cartRepository.findByUser_Id(userId)).thenReturn(Optional.of(userCart));
        when(productImageStorageService.buildPublicUrl(null)).thenReturn(null);

        CartResponse result = cartService.getCart(request, response);

        assertThat(result.id()).isEqualTo(BigInteger.ONE);
        assertThat(result.items()).hasSize(1);
        assertThat(result.items().getFirst().quantity()).isEqualTo(2);
        assertThat(result.subtotal()).isEqualByComparingTo("8.00");
        verify(cartRepository).findByUser_Id(userId);
        verify(cartGuestCookieService, never()).writeGuestCookie(any(), any());
    }

    @Test
    void getCartMergesGuestCookieIntoAuthenticatedCart() {
        UUID userId = UUID.randomUUID();
        UUID guestToken = UUID.randomUUID();
        authenticate(userId);

        User user = new User();
        user.setId(userId);
        Cart userCart = userCart(BigInteger.ONE, user);
        Cart guestCartEntity = guestCart(BigInteger.TWO, guestToken);

        Product shared = product(BigInteger.TEN, "Mug", "4.00", null);
        cartItem(BigInteger.valueOf(20), userCart, shared, 1);
        cartItem(BigInteger.valueOf(21), guestCartEntity, shared, 3);

        when(cartGuestCookieService.resolveGuestToken(request)).thenReturn(Optional.of(guestToken));
        when(cartRepository.findByUser_Id(userId)).thenReturn(Optional.of(userCart));
        when(cartRepository.findByGuestToken(guestToken)).thenReturn(Optional.of(guestCartEntity));
        when(cartRepository.save(any(Cart.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(productImageStorageService.buildPublicUrl(null)).thenReturn(null);

        CartResponse result = cartService.getCart(request, response);

        assertThat(result.items()).hasSize(1);
        assertThat(result.items().getFirst().quantity()).isEqualTo(4);
        assertThat(result.subtotal()).isEqualByComparingTo("16.00");
        verify(cartGuestCookieService).clearGuestCookie(response);
        verify(cartRepository).delete(guestCartEntity);
    }

    @Test
    void getCartCreatesGuestCartAndSetsCookieWhenAnonymous() {
        when(cartGuestCookieService.resolveGuestToken(request)).thenReturn(Optional.empty());
        when(cartRepository.save(any(Cart.class))).thenAnswer(invocation -> {
            Cart cart = invocation.getArgument(0);
            cart.setId(BigInteger.valueOf(7));
            return cart;
        });

        CartResponse result = cartService.getCart(request, response);

        ArgumentCaptor<UUID> tokenCaptor = ArgumentCaptor.forClass(UUID.class);
        verify(cartGuestCookieService).writeGuestCookie(tokenCaptor.capture(), any());
        assertThat(tokenCaptor.getValue()).isNotNull();
        assertThat(result.id()).isEqualTo(BigInteger.valueOf(7));
        assertThat(result.items()).isEmpty();
        assertThat(result.subtotal()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void addItemRejectsQuantityAboveStock() {
        UUID guestToken = UUID.randomUUID();
        Cart cart = guestCart(BigInteger.ONE, guestToken);
        Product product = product(BigInteger.TEN, "Mug", "9.50", null);
        product.setStockQuantity(1);

        when(cartGuestCookieService.resolveGuestToken(request)).thenReturn(Optional.of(guestToken));
        when(cartRepository.findByGuestToken(guestToken)).thenReturn(Optional.of(cart));
        when(productRepository.findById(BigInteger.TEN)).thenReturn(Optional.of(product));
        when(cartItemRepository.findByCart_IdAndProduct_Id(BigInteger.ONE, BigInteger.TEN))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.addItem(new AddCartItemRequest("10", 2), request, response))
                .isInstanceOf(backend.exception.InsufficientStockException.class)
                .hasMessageContaining("exceeds available stock");
        verify(cartRepository, never()).save(any());
    }

    @Test
    void updateQuantityRejectsQuantityAboveStock() {
        UUID guestToken = UUID.randomUUID();
        Cart cart = guestCart(BigInteger.ONE, guestToken);
        Product product = product(BigInteger.TEN, "Mug", "5.00", null);
        product.setStockQuantity(2);
        CartItem item = cartItem(BigInteger.valueOf(5), cart, product, 1);

        when(cartGuestCookieService.resolveGuestToken(request)).thenReturn(Optional.of(guestToken));
        when(cartRepository.findByGuestToken(guestToken)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findByIdAndCart_Id(BigInteger.valueOf(5), BigInteger.ONE))
                .thenReturn(Optional.of(item));

        assertThatThrownBy(() -> cartService.updateItemQuantity(
                BigInteger.valueOf(5),
                new UpdateCartItemRequest(3),
                request,
                response
        )).isInstanceOf(backend.exception.InsufficientStockException.class);
        verify(cartRepository, never()).save(any());
    }

    @Test
    void mergeGuestIntoUserCartCapsCombinedQuantityToStock() {
        UUID userId = UUID.randomUUID();
        UUID guestToken = UUID.randomUUID();
        authenticate(userId);

        User user = new User();
        user.setId(userId);
        Cart userCart = userCart(BigInteger.ONE, user);
        Cart guestCartEntity = guestCart(BigInteger.TWO, guestToken);
        Product shared = product(BigInteger.TEN, "Mug", "4.00", null);
        shared.setStockQuantity(3);
        CartItem userLine = cartItem(BigInteger.valueOf(20), userCart, shared, 2);
        cartItem(BigInteger.valueOf(21), guestCartEntity, shared, 2);

        when(cartGuestCookieService.resolveGuestToken(request)).thenReturn(Optional.of(guestToken));
        when(cartRepository.findByUser_Id(userId)).thenReturn(Optional.of(userCart));
        when(cartRepository.findByGuestToken(guestToken)).thenReturn(Optional.of(guestCartEntity));
        when(cartRepository.save(any(Cart.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(productImageStorageService.buildPublicUrl(null)).thenReturn(null);

        CartResponse result = cartService.getCart(request, response);

        assertThat(userLine.getQuantity()).isEqualTo(3);
        assertThat(result.warnings()).contains(CartMergeService.QUANTITY_CAPPED);
        verify(cartRepository).delete(guestCartEntity);
    }

    @Test
    void restoreOrderItemsRestoresGuestCartWithoutHttp() {
        UUID guestToken = UUID.randomUUID();
        Cart cart = guestCart(BigInteger.ONE, guestToken);
        Product product = product(BigInteger.TEN, "Mug", "4.00", null);
        Order order = new Order();
        order.setId(BigInteger.TWO);
        order.setGuestCartToken(guestToken);
        OrderItem line = new OrderItem();
        line.setProduct(product);
        line.setQuantity(2);
        line.setName("Mug");
        line.setUnitPriceAtPurchase(product.getPrice());
        order.setOrderItems(java.util.List.of(line));

        when(cartRepository.findByGuestToken(guestToken)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findByCart_IdAndProduct_Id(BigInteger.ONE, BigInteger.TEN))
                .thenReturn(Optional.empty());
        when(cartRepository.save(any(Cart.class))).thenAnswer(invocation -> invocation.getArgument(0));

        cartService.restoreOrderItems(order);

        assertThat(cart.getCartItems()).hasSize(1);
        assertThat(cart.getCartItems().getFirst().getQuantity()).isEqualTo(2);
        verify(cartRepository).save(cart);
    }

    private void authenticate(UUID userId) {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .claim("sub", userId.toString())
                .claim("Role", "USER")
                .build();
        // Two-arg constructor marks the token authenticated (single-arg does not).
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt, java.util.List.of()));
    }

    private static Cart guestCart(BigInteger id, UUID guestToken) {
        Cart cart = new Cart();
        cart.setId(id);
        cart.setGuestToken(guestToken);
        cart.setCreatedAt(Instant.now());
        cart.setUpdatedAt(Instant.now());
        cart.setExpiresAt(Instant.now().plusSeconds(86_400));
        cart.setCartItems(new ArrayList<>());
        return cart;
    }

    private static Cart userCart(BigInteger id, User user) {
        Cart cart = new Cart();
        cart.setId(id);
        cart.setUser(user);
        cart.setCreatedAt(Instant.now());
        cart.setUpdatedAt(Instant.now());
        cart.setCartItems(new ArrayList<>());
        return cart;
    }

    private static Product product(BigInteger id, String name, String price, String imageKey) {
        Product product = new Product();
        product.setId(id);
        product.setName(name);
        product.setPrice(new BigDecimal(price));
        product.setImageObjectKey(imageKey);
        product.setStockQuantity(100);
        return product;
    }

    private static CartItem cartItem(BigInteger id, Cart cart, Product product, long quantity) {
        CartItem item = new CartItem();
        item.setId(id);
        item.setCart(cart);
        item.setProduct(product);
        item.setName(product.getName());
        item.setQuantity(quantity);
        item.setUnitPriceAtPurchase(product.getPrice());
        item.setCreatedAt(Instant.now());
        item.setUpdatedAt(Instant.now());
        cart.getCartItems().add(item);
        return item;
    }
}
