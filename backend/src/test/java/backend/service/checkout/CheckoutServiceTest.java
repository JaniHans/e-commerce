package backend.service.checkout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.config.CheckoutProperties;
import backend.config.StripeProperties;
import backend.dto.checkout.CheckoutRequest;
import backend.dto.checkout.OrderResponse;
import backend.dto.checkout.ShippingAddressRequest;
import backend.entity.Address;
import backend.entity.Cart;
import backend.entity.CartItem;
import backend.entity.Order;
import backend.entity.Payment;
import backend.entity.Product;
import backend.entity.Profile;
import backend.entity.User;
import backend.exception.AddressValidationRejectedException;
import backend.exception.EmptyCartException;
import backend.exception.InsufficientStockException;
import backend.exception.PaymentAuthorizationFailedException;
import backend.exception.PaymentProviderUnavailableException;
import backend.exception.ResourceNotFoundException;
import backend.exception.UnsupportedPaymentMethodException;
import backend.messaging.PaymentStatusMessage;
import backend.messaging.PaymentStatusPublisher;
import backend.repository.GuestUserRepository;
import backend.repository.OrderRepository;
import backend.repository.UserRepository;
import backend.security.AuthenticatedUserIdResolver;
import backend.security.RefreshTokenGenerator;
import backend.service.address.AddressValidationService;
import backend.service.cart.CartService;
import backend.service.delivery.DeliveryOptionService;
import backend.service.inventory.InventoryStockService;
import backend.service.payment.OrderPaymentSettlementService;
import backend.service.payment.PaymentDeclineMapper;
import backend.service.payment.StripePaymentClient;
import backend.service.payment.StripePaymentIntent;
import jakarta.servlet.http.Cookie;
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
    private StripePaymentClient stripePaymentClient;
    @Mock
    private InventoryStockService inventoryStockService;
    @Mock
    private OrderPaymentSettlementService orderPaymentSettlementService;
    @Mock
    private PaymentStatusPublisher paymentStatusPublisher;
    @Mock
    private HttpServletRequest request;
    @Mock
    private HttpServletResponse response;
    @Mock
    private jakarta.persistence.EntityManager entityManager;
    @Mock
    private DeliveryOptionService deliveryOptionService;

    private CheckoutService checkoutService;
    private CheckoutProperties checkoutProperties;
    private StripeProperties stripeProperties;
    private CheckoutHoldService checkoutHoldService;
    private Order lastSavedOrder;

    @BeforeEach
    void setUp() {
        checkoutProperties = new CheckoutProperties();
        checkoutProperties.setAllowedCountries(List.of("EE", "FI"));
        checkoutProperties.setShippingStandardAmount(new BigDecimal("4.90"));
        checkoutProperties.setShippingExpressAmount(new BigDecimal("9.90"));
        checkoutProperties.setGuestOrderCookieName("checkout_guest_order");
        checkoutProperties.setGuestOrderTtlDays(2);
        checkoutProperties.setGuestOrderCookieSecure(false);
        stripeProperties = new StripeProperties();
        stripeProperties.setSecretKey("sk_test_placeholder");
        stripeProperties.setCurrency("eur");
        checkoutHoldService = new CheckoutHoldService(
                cartService,
                userRepository,
                orderRepository,
                new CheckoutOrderFactory(guestUserRepository),
                addressValidationService,
                checkoutProperties,
                new AuthenticatedUserIdResolver(),
                inventoryStockService,
                orderPaymentSettlementService,
                deliveryOptionService
        );
        checkoutService = new CheckoutService(
                cartService,
                userRepository,
                orderRepository,
                checkoutProperties,
                stripeProperties,
                new AuthenticatedUserIdResolver(),
                stripePaymentClient,
                orderPaymentSettlementService,
                paymentStatusPublisher,
                new CheckoutGuestOrderCookieService(checkoutProperties),
                checkoutHoldService,
                entityManager,
                deliveryOptionService
        );
        lenient().when(deliveryOptionService.amountForActive("standard"))
                .thenReturn(new BigDecimal("4.90"));
        lenient().when(deliveryOptionService.listActiveShippingMethods()).thenReturn(List.of(
                new backend.dto.checkout.ShippingMethodResponse("standard", "Standard", new BigDecimal("4.90")),
                new backend.dto.checkout.ShippingMethodResponse("express", "Express", new BigDecimal("9.90"))
        ));
        lenient().when(deliveryOptionService.findIncludingInactive(any()))
                .thenReturn(Optional.empty());
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void placeOrderCreatesStripeIntentClearsCartAndDoesNotEmailYet() {
        Cart cart = cartWithMug(2);
        when(cartService.requireLockedCart(request, response)).thenReturn(cart);
        stubPersistedOrder();
        when(guestUserRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(stripePaymentClient.createPaymentIntent(eq(BigInteger.valueOf(42)), any(BigDecimal.class)))
                .thenReturn(new StripePaymentIntent("pi_test", "secret_test", "requires_payment_method"));

        OrderResponse result = checkoutService.placeOrder(validRequest(), request, response);

        assertThat(result.id()).isEqualByComparingTo(BigInteger.valueOf(42));
        assertThat(result.status()).isEqualTo("pending");
        assertThat(result.paymentStatus()).isEqualTo("pending");
        assertThat(result.paymentMethod()).isEqualTo("stripe");
        assertThat(result.paymentClientSecret()).isEqualTo("secret_test");
        assertThat(result.subtotal()).isEqualByComparingTo("19.00");
        assertThat(result.total()).isEqualByComparingTo("23.90");
        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository, org.mockito.Mockito.atLeastOnce()).save(orderCaptor.capture());
        assertThat(orderCaptor.getValue().getPayment().getProviderReference()).isEqualTo("pi_test");
        String accessHash = lastSavedOrder.getCheckoutAccessTokenHash();
        assertThat(accessHash).isNotBlank().isNotEqualTo("42");
        verify(cartService).clearLineItems(cart);
        verify(inventoryStockService).decrementForCartItems(cart.getCartItems());
        verify(orderPaymentSettlementService, never()).settle(any());
    }

    @Test
    void placeOrderAbortsHoldWhenStripeCreateFails() {
        Cart cart = cartWithMug(1);
        when(cartService.requireLockedCart(request, response)).thenReturn(cart);
        stubPersistedOrder();
        when(guestUserRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(stripePaymentClient.createPaymentIntent(any(), any()))
                .thenThrow(new PaymentProviderUnavailableException("Payment service unavailable"));
        when(orderPaymentSettlementService.settle(any(PaymentStatusMessage.class)))
                .thenReturn(OrderPaymentSettlementService.Outcome.APPLIED_FAILED);

        assertThatThrownBy(() -> checkoutService.placeOrder(validRequest(), request, response))
                .isInstanceOf(PaymentProviderUnavailableException.class);
        verify(cartService).clearLineItems(cart);
        verify(orderPaymentSettlementService).settle(any(PaymentStatusMessage.class));
        verify(stripePaymentClient, never()).cancelPaymentIntent(any());
    }

    @Test
    void placeOrderRejectsNonCardPayment() {
        when(cartService.requireLockedCart(request, response)).thenReturn(cartWithMug(1));
        CheckoutRequest paypal = new CheckoutRequest(
                "guest@example.test",
                "Ada",
                "Lovelace",
                "+3725550000",
                new ShippingAddressRequest("Narva mnt 1", "Tallinn", null, "10117", "EE"),
                "standard",
                "paypal"
        );

        assertThatThrownBy(() -> checkoutService.placeOrder(paypal, request, response))
                .isInstanceOf(UnsupportedPaymentMethodException.class);
        verify(orderRepository, never()).save(any());
        verify(stripePaymentClient, never()).createPaymentIntent(any(), any());
    }

    @Test
    void placeOrderDoesNotInsertWhenCartIsEmpty() {
        Cart cart = new Cart();
        cart.setCartItems(new ArrayList<>());
        when(cartService.requireLockedCart(request, response)).thenReturn(cart);

        assertThatThrownBy(() -> checkoutService.placeOrder(validRequest(), request, response))
                .isInstanceOf(EmptyCartException.class);
        verify(orderRepository, never()).save(any());
        verify(addressValidationService, never()).validate(any());
        verify(orderPaymentSettlementService, never()).settle(any());
    }

    @Test
    void placeOrderDoesNotInsertWhenGoogleRejectsAddress() {
        when(cartService.requireLockedCart(request, response)).thenReturn(cartWithMug(1));
        doThrow(new AddressValidationRejectedException(
                "Address could not be validated",
                Map.of("shippingAddress.street", "Address must resolve to a building (premise)")))
                .when(addressValidationService).validate(any());

        assertThatThrownBy(() -> checkoutService.placeOrder(validRequest(), request, response))
                .isInstanceOf(AddressValidationRejectedException.class);
        verify(orderRepository, never()).save(any());
        verify(cartService, never()).clearLineItems(any());
        verify(orderPaymentSettlementService, never()).settle(any());
    }

    @Test
    void placeOrderDoesNotInsertWhenStockIsInsufficient() {
        Cart cart = cartWithMug(5);
        cart.getCartItems().getFirst().getProduct().setStockQuantity(1);
        when(cartService.requireLockedCart(request, response)).thenReturn(cart);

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
        when(cartService.requireLockedCart(request, response)).thenReturn(cartWithMug(1));
        stubPersistedOrder();
        when(stripePaymentClient.createPaymentIntent(any(), any()))
                .thenReturn(new StripePaymentIntent("pi_user", "secret_user", "requires_payment_method"));

        checkoutService.placeOrder(validRequest(), request, response);

        assertThat(user.getProfile()).isNull();
        assertThat(user.getAddress()).isNull();
        verify(userRepository, never()).save(any());
        verify(guestUserRepository, never()).save(any());
        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository, org.mockito.Mockito.atLeastOnce()).save(orderCaptor.capture());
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
        assertThat(session.paymentCurrency()).isEqualTo("eur");
        assertThat(session.shippingMethods()).extracting(backend.dto.checkout.ShippingMethodResponse::code)
                .containsExactly("standard", "express");
        assertThat(session.shippingMethods()).extracting(backend.dto.checkout.ShippingMethodResponse::amount)
                .containsExactly(new BigDecimal("4.90"), new BigDecimal("9.90"));
    }

    @Test
    void getSessionPrefillsNameAndAddressWhenProfileRowsExist() {
        UUID userId = UUID.randomUUID();
        authenticate(userId);
        User user = new User();
        user.setId(userId);
        user.setEmail("shopper@example.test");
        Profile profile = new Profile();
        profile.setFirstName("Ada");
        profile.setLastName("Lovelace");
        user.setProfile(profile);
        Address address = new Address();
        address.setStreet("Narva mnt 1");
        address.setCity("Tallinn");
        address.setState("Harju");
        address.setZipCode("10117");
        address.setCountry("EE");
        address.setPhoneNumber("+3725550000");
        user.setAddress(address);
        Cart cart = cartWithMug(1);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(cartService.requireCart(request, response)).thenReturn(cart);
        when(cartService.toResponse(cart)).thenReturn(new backend.dto.cart.CartResponse(
                cart.getId(), List.of(), BigDecimal.ZERO));

        var session = checkoutService.getSession(request, response);

        assertThat(session.prefill().email()).isEqualTo("shopper@example.test");
        assertThat(session.prefill().firstName()).isEqualTo("Ada");
        assertThat(session.prefill().lastName()).isEqualTo("Lovelace");
        assertThat(session.prefill().phone()).isEqualTo("+3725550000");
        assertThat(session.prefill().shippingAddress().street()).isEqualTo("Narva mnt 1");
        assertThat(session.prefill().shippingAddress().postalCode()).isEqualTo("10117");
        assertThat(session.prefill().shippingAddress().country()).isEqualTo("EE");
    }

    @Test
    void placeOrderRejectsCountryOutsideAllowListWithoutCallingGoogle() {
        when(cartService.requireLockedCart(request, response)).thenReturn(cartWithMug(1));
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

    @Test
    void confirmPaymentMarksOrderPaidWhenStripeSucceeded() {
        Order order = pendingGuestOrder(BigInteger.valueOf(42), "pi_test");
        bindGuestOrderCookie(order);
        when(orderRepository.findById(BigInteger.valueOf(42))).thenReturn(Optional.of(order));
        when(stripePaymentClient.retrievePaymentIntent("pi_test"))
                .thenReturn(new StripePaymentIntent("pi_test", null, "succeeded"));
        when(orderPaymentSettlementService.settle(any(PaymentStatusMessage.class))).thenAnswer(invocation -> {
            order.setStatus(CheckoutOrderFactory.ORDER_PAID);
            order.getPayment().setStatus(CheckoutOrderFactory.PAYMENT_SUCCEEDED);
            return OrderPaymentSettlementService.Outcome.APPLIED_PAID;
        });

        OrderResponse result = checkoutService.confirmPayment(BigInteger.valueOf(42), request, response);

        assertThat(result.status()).isEqualTo("paid");
        assertThat(result.paymentStatus()).isEqualTo("succeeded");
        assertThat(result.paymentClientSecret()).isNull();
        ArgumentCaptor<PaymentStatusMessage> messageCaptor = ArgumentCaptor.forClass(PaymentStatusMessage.class);
        verify(orderPaymentSettlementService).settle(messageCaptor.capture());
        verify(paymentStatusPublisher).publish(messageCaptor.getValue());
        assertThat(messageCaptor.getValue().status()).isEqualTo(PaymentStatusMessage.SUCCEEDED);
    }

    @Test
    void confirmPaymentDoesNotPublishWhenSettlementAlreadyApplied() {
        Order order = pendingGuestOrder(BigInteger.valueOf(42), "pi_test");
        bindGuestOrderCookie(order);
        when(orderRepository.findById(BigInteger.valueOf(42))).thenReturn(Optional.of(order));
        when(stripePaymentClient.retrievePaymentIntent("pi_test"))
                .thenReturn(new StripePaymentIntent("pi_test", null, "succeeded"));
        when(orderPaymentSettlementService.settle(any(PaymentStatusMessage.class))).thenAnswer(invocation -> {
            order.setStatus(CheckoutOrderFactory.ORDER_PAID);
            order.getPayment().setStatus(CheckoutOrderFactory.PAYMENT_SUCCEEDED);
            return OrderPaymentSettlementService.Outcome.ALREADY_TERMINAL;
        });

        OrderResponse result = checkoutService.confirmPayment(BigInteger.valueOf(42), request, response);

        assertThat(result.status()).isEqualTo("paid");
        verify(orderPaymentSettlementService).settle(any(PaymentStatusMessage.class));
        verify(paymentStatusPublisher, never()).publish(any());
    }

    @Test
    void confirmPaymentIsIdempotentWhenAlreadyPaid() {
        Order order = pendingGuestOrder(BigInteger.valueOf(7), "pi_done");
        order.setStatus(CheckoutOrderFactory.ORDER_PAID);
        order.getPayment().setStatus(CheckoutOrderFactory.PAYMENT_SUCCEEDED);
        bindGuestOrderCookie(order);
        when(orderRepository.findById(BigInteger.valueOf(7))).thenReturn(Optional.of(order));

        OrderResponse result = checkoutService.confirmPayment(BigInteger.valueOf(7), request, response);

        assertThat(result.status()).isEqualTo("paid");
        verify(stripePaymentClient, never()).retrievePaymentIntent(any());
        verify(orderPaymentSettlementService, never()).settle(any());
        verify(paymentStatusPublisher, never()).publish(any());
    }

    @Test
    void confirmPaymentRejectsWhenStripeHasNotSucceeded() {
        Order order = pendingGuestOrder(BigInteger.TWO, "pi_open");
        bindGuestOrderCookie(order);
        when(orderRepository.findById(BigInteger.TWO)).thenReturn(Optional.of(order));
        when(stripePaymentClient.retrievePaymentIntent("pi_open"))
                .thenReturn(new StripePaymentIntent("pi_open", null, "requires_payment_method"));

        assertThatThrownBy(() -> checkoutService.confirmPayment(BigInteger.TWO, request, response))
                .isInstanceOf(PaymentAuthorizationFailedException.class)
                .satisfies(thrown -> assertThat(((PaymentAuthorizationFailedException) thrown).getCode())
                        .isEqualTo(PaymentDeclineMapper.PAYMENT_INCOMPLETE));
        assertThat(order.getStatus()).isEqualTo("pending");
        verify(orderPaymentSettlementService, never()).settle(any());
        verify(paymentStatusPublisher, never()).publish(any());
    }

    @Test
    void confirmPaymentDoesNotCancelOnInsufficientFunds() {
        Order order = pendingGuestOrder(BigInteger.TEN, "pi_declined");
        bindGuestOrderCookie(order);
        when(orderRepository.findById(BigInteger.TEN)).thenReturn(Optional.of(order));
        when(stripePaymentClient.retrievePaymentIntent("pi_declined"))
                .thenReturn(new StripePaymentIntent("pi_declined", null, "requires_payment_method", "insufficient_funds"));

        assertThatThrownBy(() -> checkoutService.confirmPayment(BigInteger.TEN, request, response))
                .isInstanceOf(PaymentAuthorizationFailedException.class)
                .satisfies(thrown -> assertThat(((PaymentAuthorizationFailedException) thrown).getCode())
                        .isEqualTo(PaymentDeclineMapper.INSUFFICIENT_FUNDS));
        assertThat(order.getStatus()).isEqualTo("pending");
        verify(orderPaymentSettlementService, never()).settle(any());
        verify(paymentStatusPublisher, never()).publish(any());
    }

    @Test
    void confirmPaymentSettlesCanceledPaymentIntent() {
        Order order = pendingGuestOrder(BigInteger.valueOf(8), "pi_canceled");
        bindGuestOrderCookie(order);
        when(orderRepository.findById(BigInteger.valueOf(8))).thenReturn(Optional.of(order));
        when(stripePaymentClient.retrievePaymentIntent("pi_canceled"))
                .thenReturn(new StripePaymentIntent("pi_canceled", null, "canceled"));
        when(orderPaymentSettlementService.settle(any(PaymentStatusMessage.class)))
                .thenReturn(OrderPaymentSettlementService.Outcome.APPLIED_FAILED);

        assertThatThrownBy(() -> checkoutService.confirmPayment(BigInteger.valueOf(8), request, response))
                .isInstanceOf(PaymentAuthorizationFailedException.class);
        ArgumentCaptor<PaymentStatusMessage> messageCaptor = ArgumentCaptor.forClass(PaymentStatusMessage.class);
        verify(orderPaymentSettlementService).settle(messageCaptor.capture());
        verify(paymentStatusPublisher).publish(messageCaptor.getValue());
        assertThat(messageCaptor.getValue().status()).isEqualTo(PaymentStatusMessage.CANCELED);
    }

    @Test
    void confirmPaymentAllowsGuestOrderWhenCallerHasCookieEvenIfJwtPresent() {
        UUID userId = UUID.randomUUID();
        authenticate(userId);
        Order order = pendingGuestOrder(BigInteger.valueOf(11), "pi_guest_login");
        bindGuestOrderCookie(order);
        when(orderRepository.findById(BigInteger.valueOf(11))).thenReturn(Optional.of(order));
        when(stripePaymentClient.retrievePaymentIntent("pi_guest_login"))
                .thenReturn(new StripePaymentIntent("pi_guest_login", null, "succeeded"));
        when(orderPaymentSettlementService.settle(any(PaymentStatusMessage.class))).thenAnswer(invocation -> {
            order.setStatus(CheckoutOrderFactory.ORDER_PAID);
            order.getPayment().setStatus(CheckoutOrderFactory.PAYMENT_SUCCEEDED);
            return OrderPaymentSettlementService.Outcome.APPLIED_PAID;
        });

        OrderResponse result = checkoutService.confirmPayment(BigInteger.valueOf(11), request, response);

        assertThat(result.status()).isEqualTo("paid");
    }

    @Test
    void confirmPaymentRejectsGuestWithoutCheckoutCookie() {
        Order order = pendingGuestOrder(BigInteger.valueOf(3), "pi_guest");
        when(orderRepository.findById(BigInteger.valueOf(3))).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> checkoutService.confirmPayment(BigInteger.valueOf(3), request, response))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(stripePaymentClient, never()).retrievePaymentIntent(any());
    }

    @Test
    void confirmPaymentRejectsGuestWhenCookieTokenIsWrong() {
        Order order = pendingGuestOrder(BigInteger.valueOf(4), "pi_guest");
        bindGuestOrderCookie(order);
        byte[] otherBytes = RefreshTokenGenerator.refreshToken();
        when(request.getCookies()).thenReturn(new Cookie[]{
                new Cookie(checkoutProperties.getGuestOrderCookieName(),
                        RefreshTokenGenerator.transportToken(otherBytes))
        });
        when(orderRepository.findById(BigInteger.valueOf(4))).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> checkoutService.confirmPayment(BigInteger.valueOf(4), request, response))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(stripePaymentClient, never()).retrievePaymentIntent(any());
    }

    @Test
    void confirmPaymentRejectsGuestWhenCookieIsOrderIdString() {
        Order order = pendingGuestOrder(BigInteger.valueOf(5), "pi_guest");
        byte[] tokenBytes = RefreshTokenGenerator.refreshToken();
        order.setCheckoutAccessTokenHash(RefreshTokenGenerator.hashToken(tokenBytes));
        when(request.getCookies()).thenReturn(new Cookie[]{
                new Cookie(checkoutProperties.getGuestOrderCookieName(), order.getId().toString())
        });
        when(orderRepository.findById(BigInteger.valueOf(5))).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> checkoutService.confirmPayment(BigInteger.valueOf(5), request, response))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(stripePaymentClient, never()).retrievePaymentIntent(any());
    }

    @Test
    void confirmPaymentAllowsOwnerWithoutCheckoutCookie() {
        UUID userId = UUID.randomUUID();
        authenticate(userId);
        User user = new User();
        user.setId(userId);
        Order order = pendingGuestOrder(BigInteger.valueOf(6), "pi_owner");
        order.setUser(user);
        when(orderRepository.findById(BigInteger.valueOf(6))).thenReturn(Optional.of(order));
        when(stripePaymentClient.retrievePaymentIntent("pi_owner"))
                .thenReturn(new StripePaymentIntent("pi_owner", null, "succeeded"));
        when(orderPaymentSettlementService.settle(any(PaymentStatusMessage.class))).thenAnswer(invocation -> {
            order.setStatus(CheckoutOrderFactory.ORDER_PAID);
            order.getPayment().setStatus(CheckoutOrderFactory.PAYMENT_SUCCEEDED);
            return OrderPaymentSettlementService.Outcome.APPLIED_PAID;
        });

        OrderResponse result = checkoutService.confirmPayment(BigInteger.valueOf(6), request, response);

        assertThat(result.status()).isEqualTo("paid");
        verify(stripePaymentClient).retrievePaymentIntent("pi_owner");
    }

    private void stubPersistedOrder() {
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            if (order.getId() == null) {
                order.setId(BigInteger.valueOf(42));
            }
            lastSavedOrder = order;
            return order;
        });
        lenient().when(orderRepository.findById(any())).thenAnswer(invocation -> Optional.ofNullable(lastSavedOrder));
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

    private static Order pendingGuestOrder(BigInteger id, String paymentIntentId) {
        Order order = new Order();
        order.setId(id);
        order.setStatus(CheckoutOrderFactory.ORDER_PENDING);
        order.setShippingAmount(new BigDecimal("4.90"));
        order.setCreatedAt(Instant.now());
        order.setUpdatedAt(Instant.now());
        Payment payment = new Payment();
        payment.setAmount(new BigDecimal("23.90"));
        payment.setProvider(CheckoutOrderFactory.PROVIDER_STRIPE);
        payment.setStatus(CheckoutOrderFactory.PAYMENT_PENDING);
        payment.setProviderReference(paymentIntentId);
        payment.setOrder(order);
        order.setPayment(payment);
        return order;
    }

    private void bindGuestOrderCookie(Order order) {
        byte[] tokenBytes = RefreshTokenGenerator.refreshToken();
        order.setCheckoutAccessTokenHash(RefreshTokenGenerator.hashToken(tokenBytes));
        when(request.getCookies()).thenReturn(new Cookie[]{
                new Cookie(
                        checkoutProperties.getGuestOrderCookieName(),
                        RefreshTokenGenerator.transportToken(tokenBytes))
        });
    }

    private static Cart cartWithMug(long quantity) {
        Product product = new Product();
        product.setId(BigInteger.TEN);
        product.setName("Mug");
        product.setPrice(new BigDecimal("9.50"));
        product.setStockQuantity(10);
        Cart cart = new Cart();
        cart.setId(BigInteger.ONE);
        cart.setGuestToken(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));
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
