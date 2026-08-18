package backend.service.checkout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.config.CheckoutProperties;
import backend.dto.checkout.CheckoutRequest;
import backend.dto.checkout.OrderResponse;
import backend.dto.checkout.ShippingAddressRequest;
import backend.entity.Cart;
import backend.entity.CartItem;
import backend.entity.Order;
import backend.entity.Product;
import backend.entity.User;
import backend.event.OrderPlacedEvent;
import backend.exception.AddressValidationRejectedException;
import backend.exception.EmptyCartException;
import backend.exception.InsufficientStockException;
import backend.repository.GuestUserRepository;
import backend.repository.OrderRepository;
import backend.repository.UserRepository;
import backend.security.AuthenticatedUserIdResolver;
import backend.service.address.AddressValidationService;
import backend.service.cart.CartService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

@ExtendWith(MockitoExtension.class)
class CheckoutServiceTest {

    @Mock
    private CartService cartService;
    @Mock
    private UserRepository userRepository;
    @Mock
    private OrderRepository orderRepository;
    @Mock
    private GuestUserRepository guestUserRepository;
    @Mock
    private AddressValidationService addressValidationService;
    @Mock
    private ApplicationEventPublisher eventPublisher;
    @Mock
    private HttpServletRequest request;
    @Mock
    private HttpServletResponse response;

    private CheckoutService checkoutService;
    private CheckoutProperties checkoutProperties;

    @BeforeEach
    void setUp() {
        checkoutProperties = new CheckoutProperties();
        checkoutProperties.setAllowedCountries(List.of("EE", "FI"));
        checkoutProperties.setShippingStandardAmount(new BigDecimal("4.90"));
        checkoutProperties.setShippingExpressAmount(new BigDecimal("9.90"));
        checkoutService = new CheckoutService(
                cartService,
                userRepository,
                orderRepository,
                new CheckoutOrderFactory(guestUserRepository),
                addressValidationService,
                checkoutProperties,
                new AuthenticatedUserIdResolver(),
                eventPublisher
        );
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void placeOrderPersistsPendingOrderPublishesEventAndClearsCart() {
        Cart cart = cartWithMug(2);
        when(cartService.requireCart(request, response)).thenReturn(cart);
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            order.setId(BigInteger.valueOf(42));
            return order;
        });
        when(guestUserRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        OrderResponse result = checkoutService.placeOrder(validRequest(), request, response);

        assertThat(result.id()).isEqualByComparingTo(BigInteger.valueOf(42));
        assertThat(result.status()).isEqualTo("pending");
        assertThat(result.paymentStatus()).isEqualTo("pending");
        assertThat(result.subtotal()).isEqualByComparingTo("19.00");
        assertThat(result.shippingAmount()).isEqualByComparingTo("4.90");
        assertThat(result.total()).isEqualByComparingTo("23.90");
        verify(cartService).clearLineItems(cart);
        ArgumentCaptor<OrderPlacedEvent> eventCaptor = ArgumentCaptor.forClass(OrderPlacedEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().orderId()).isEqualByComparingTo(BigInteger.valueOf(42));
        assertThat(eventCaptor.getValue().status()).isEqualTo("pending");
    }

    @Test
    void placeOrderDoesNotInsertWhenCartIsEmpty() {
        Cart cart = new Cart();
        cart.setCartItems(new ArrayList<>());
        when(cartService.requireCart(request, response)).thenReturn(cart);

        assertThatThrownBy(() -> checkoutService.placeOrder(validRequest(), request, response))
                .isInstanceOf(EmptyCartException.class);
        verify(orderRepository, never()).save(any());
        verify(addressValidationService, never()).validate(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void placeOrderDoesNotInsertWhenGoogleRejectsAddress() {
        when(cartService.requireCart(request, response)).thenReturn(cartWithMug(1));
        doThrow(new AddressValidationRejectedException(
                "Address could not be validated",
                Map.of("shippingAddress.street", "Address must resolve to a building (premise)")))
                .when(addressValidationService).validate(any());

        assertThatThrownBy(() -> checkoutService.placeOrder(validRequest(), request, response))
                .isInstanceOf(AddressValidationRejectedException.class);
        verify(orderRepository, never()).save(any());
        verify(cartService, never()).clearLineItems(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void placeOrderDoesNotInsertWhenStockIsInsufficient() {
        Cart cart = cartWithMug(5);
        cart.getCartItems().getFirst().getProduct().setStockQuantity(1);
        when(cartService.requireCart(request, response)).thenReturn(cart);

        assertThatThrownBy(() -> checkoutService.placeOrder(validRequest(), request, response))
                .isInstanceOf(InsufficientStockException.class);
        verify(orderRepository, never()).save(any());
        verify(addressValidationService, never()).validate(any());
    }

    @Test
    void placeOrderForLoggedInUserWithoutProfileDoesNotWriteProfileOrAddress() {
        UUID userId = UUID.randomUUID();
        authenticate(userId);
        User user = new User();
        user.setId(userId);
        user.setEmail("shopper@example.test");
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(cartService.requireCart(request, response)).thenReturn(cartWithMug(1));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            order.setId(BigInteger.ONE);
            return order;
        });

        checkoutService.placeOrder(validRequest(), request, response);

        assertThat(user.getProfile()).isNull();
        assertThat(user.getAddress()).isNull();
        verify(userRepository, never()).save(any());
        verify(guestUserRepository, never()).save(any());
        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(orderCaptor.capture());
        assertThat(orderCaptor.getValue().getUser()).isSameAs(user);
        assertThat(orderCaptor.getValue().getGuestUser()).isNull();
    }

    @Test
    void getSessionPrefillsEmailOnlyWhenProfileAndAddressAreMissing() {
        UUID userId = UUID.randomUUID();
        authenticate(userId);
        User user = new User();
        user.setId(userId);
        user.setEmail("shopper@example.test");
        Cart cart = cartWithMug(1);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(cartService.requireCart(request, response)).thenReturn(cart);
        when(cartService.toResponse(cart)).thenReturn(new backend.dto.cart.CartResponse(
                cart.getId(), List.of(), BigDecimal.ZERO));

        var session = checkoutService.getSession(request, response);

        assertThat(session.prefill().email()).isEqualTo("shopper@example.test");
        assertThat(session.prefill().firstName()).isEmpty();
        assertThat(session.prefill().lastName()).isEmpty();
        assertThat(session.prefill().shippingAddress().street()).isEmpty();
    }

    @Test
    void placeOrderRejectsCountryOutsideAllowListWithoutCallingGoogle() {
        when(cartService.requireCart(request, response)).thenReturn(cartWithMug(1));
        CheckoutRequest body = new CheckoutRequest(
                "guest@example.test",
                "Ada",
                "Lovelace",
                "+3725550000",
                new ShippingAddressRequest("Narva mnt 1", "Tallinn", null, "10117", "US"),
                "standard",
                "card"
        );

        assertThatThrownBy(() -> checkoutService.placeOrder(body, request, response))
                .isInstanceOf(AddressValidationRejectedException.class);
        verify(addressValidationService, never()).validate(any());
        verify(orderRepository, never()).save(any());
    }

    private static CheckoutRequest validRequest() {
        return new CheckoutRequest(
                "guest@example.test",
                "Ada",
                "Lovelace",
                "+3725550000",
                new ShippingAddressRequest("Narva mnt 1", "Tallinn", null, "10117", "ee"),
                "standard",
                "card"
        );
    }

    private static Cart cartWithMug(long quantity) {
        Product product = new Product();
        product.setId(BigInteger.TEN);
        product.setName("Mug");
        product.setPrice(new BigDecimal("9.50"));
        product.setStockQuantity(10);
        Cart cart = new Cart();
        cart.setId(BigInteger.ONE);
        cart.setCartItems(new ArrayList<>());
        CartItem item = new CartItem();
        item.setId(BigInteger.valueOf(5));
        item.setCart(cart);
        item.setProduct(product);
        item.setName("Mug");
        item.setQuantity(quantity);
        item.setUnitPriceAtPurchase(product.getPrice());
        item.setCreatedAt(Instant.now());
        item.setUpdatedAt(Instant.now());
        cart.getCartItems().add(item);
        return cart;
    }

    private static void authenticate(UUID userId) {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .claim("sub", userId.toString())
                .claim("Role", "USER")
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt, List.of()));
    }
}
