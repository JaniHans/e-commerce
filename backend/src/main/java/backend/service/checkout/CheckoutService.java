package backend.service.checkout;

import backend.config.CheckoutProperties;
import backend.config.StripeProperties;
import backend.dto.checkout.CheckoutRequest;
import backend.dto.checkout.CheckoutSessionResponse;
import backend.dto.checkout.OrderResponse;
import backend.dto.checkout.ShippingAddressRequest;
import backend.dto.checkout.ShippingMethodResponse;
import backend.entity.Cart;
import backend.entity.Order;
import backend.entity.Payment;
import backend.entity.User;
import backend.exception.EmptyCartException;
import backend.exception.PaymentAuthorizationFailedException;
import backend.exception.ResourceNotFoundException;
import backend.exception.UnsupportedPaymentMethodException;
import backend.messaging.PaymentStatusMessage;
import backend.messaging.PaymentStatusPublisher;
import backend.repository.OrderRepository;
import backend.repository.UserRepository;
import backend.security.AuthenticatedUserIdResolver;
import backend.service.address.AddressValidationService;
import backend.service.cart.CartService;
import backend.service.inventory.InventoryStockService;
import backend.service.payment.OrderPaymentSettlementService;
import backend.service.payment.PaymentDeclineMapper;
import backend.service.payment.StripePaymentClient;
import backend.service.payment.StripePaymentIntent;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * One-page checkout: session prefill, pending order + Stripe PaymentIntent,
 * and confirmation after Stripe.js {@code confirmPayment}.
 */
@Slf4j
@Service
public class CheckoutService {

    static final String CARD_METHOD = "card";
    static final String STRIPE_SUCCEEDED = "succeeded";
    static final String STRIPE_CANCELED = "canceled";

    private final CartService cartService;
    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final CheckoutOrderFactory checkoutOrderFactory;
    private final AddressValidationService addressValidationService;
    private final CheckoutProperties checkoutProperties;
    private final StripeProperties stripeProperties;
    private final AuthenticatedUserIdResolver authenticatedUserIdResolver;
    private final StripePaymentClient stripePaymentClient;
    private final InventoryStockService inventoryStockService;
    private final OrderPaymentSettlementService orderPaymentSettlementService;
    private final PaymentStatusPublisher paymentStatusPublisher;

    public CheckoutService(
            CartService cartService,
            UserRepository userRepository,
            OrderRepository orderRepository,
            CheckoutOrderFactory checkoutOrderFactory,
            AddressValidationService addressValidationService,
            CheckoutProperties checkoutProperties,
            StripeProperties stripeProperties,
            AuthenticatedUserIdResolver authenticatedUserIdResolver,
            StripePaymentClient stripePaymentClient,
            InventoryStockService inventoryStockService,
            OrderPaymentSettlementService orderPaymentSettlementService,
            PaymentStatusPublisher paymentStatusPublisher) {
        this.cartService = cartService;
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
        this.checkoutOrderFactory = checkoutOrderFactory;
        this.addressValidationService = addressValidationService;
        this.checkoutProperties = checkoutProperties;
        this.stripeProperties = stripeProperties;
        this.authenticatedUserIdResolver = authenticatedUserIdResolver;
        this.stripePaymentClient = stripePaymentClient;
        this.inventoryStockService = inventoryStockService;
        this.orderPaymentSettlementService = orderPaymentSettlementService;
        this.paymentStatusPublisher = paymentStatusPublisher;
    }

    /**
     * Loads cart, shipping options, prefill, and Stripe charge currency. Does not insert an order.
     */
    @Transactional
    public CheckoutSessionResponse getSession(HttpServletRequest request, HttpServletResponse response) {
        Cart cart = cartService.requireCart(request, response);
        User user = currentUser().orElse(null);
        return new CheckoutSessionResponse(
                cartService.toResponse(cart),
                shippingMethods(),
                normalizedCountries(),
                CheckoutPrefillFactory.fromUser(user),
                stripeProperties.getCurrency()
        );
    }

    /**
     * Validates the cart and address, writes a pending order, holds stock, then creates a Stripe
     * PaymentIntent. The cart is cleared only after Stripe accepts the intent.
     */
    @Transactional
    public OrderResponse placeOrder(
            CheckoutRequest body,
            HttpServletRequest request,
            HttpServletResponse response) {
        Cart cart = cartService.requireCart(request, response);
        requireNonEmpty(cart);
        requireCardPayment(body);
        CheckoutStockChecker.requirePurchasable(cart.getCartItems());
        CheckoutRequest normalized = normalizedAddress(body);
        CheckoutAddressRules.requireSyntacticValid(normalized, checkoutProperties);
        addressValidationService.validate(normalized.shippingAddress());
        BigDecimal shippingAmount = checkoutProperties.amountFor(normalized.shippingMethod());
        BigDecimal subtotal = OrderTotals.subtotal(cart.getCartItems());
        BigDecimal total = OrderTotals.total(subtotal, shippingAmount);
        User user = currentUser().orElse(null);
        Order order = checkoutOrderFactory.create(cart, normalized, user, shippingAmount, total);
        Order saved = orderRepository.save(order);
        orderRepository.flush();
        inventoryStockService.decrementForCartItems(cart.getCartItems());
        StripePaymentIntent intent = stripePaymentClient.createPaymentIntent(saved.getId(), total);
        Payment payment = saved.getPayment();
        payment.setProviderReference(intent.id());
        payment.setUpdatedAt(Instant.now());
        cartService.clearLineItems(cart);
        log.info("Order placed [orderId={}, status={}, paymentIntentId={}]",
                saved.getId(), saved.getStatus(), intent.id());
        return CheckoutOrderMapper.toResponse(saved, intent.clientSecret());
    }

    /**
     * Marks the order paid only when Stripe retrieve reports {@code succeeded}.
     * Failed terminal states restore stock via the shared settlement service.
     */
    @Transactional(noRollbackFor = PaymentAuthorizationFailedException.class)
    public OrderResponse confirmPayment(
            BigInteger orderId,
            HttpServletRequest request,
            HttpServletResponse response) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        requireOrderAccess(order);
        Payment payment = order.getPayment();
        if (payment == null || payment.getProviderReference() == null || payment.getProviderReference().isBlank()) {
            throw new PaymentAuthorizationFailedException("Payment has not been initialized");
        }
        if (CheckoutOrderFactory.ORDER_PAID.equals(order.getStatus())
                && CheckoutOrderFactory.PAYMENT_SUCCEEDED.equals(payment.getStatus())) {
            return CheckoutOrderMapper.toResponse(order);
        }
        if (CheckoutOrderFactory.ORDER_CANCELLED.equals(order.getStatus())
                && CheckoutOrderFactory.PAYMENT_FAILED.equals(payment.getStatus())) {
            throw new PaymentAuthorizationFailedException(
                    PaymentDeclineMapper.PAYMENT_FAILED,
                    PaymentDeclineMapper.userMessage(PaymentDeclineMapper.PAYMENT_FAILED));
        }
        StripePaymentIntent intent = stripePaymentClient.retrievePaymentIntent(payment.getProviderReference());
        if (STRIPE_SUCCEEDED.equals(intent.status())) {
            PaymentStatusMessage message = new PaymentStatusMessage(
                    "confirm:" + intent.id(),
                    order.getId(),
                    intent.id(),
                    PaymentStatusMessage.SUCCEEDED,
                    null);
            orderPaymentSettlementService.settle(message);
            paymentStatusPublisher.publish(message);
            Order paid = orderRepository.findById(order.getId()).orElse(order);
            log.info("Payment confirmed [orderId={}, paymentIntentId={}]", paid.getId(), intent.id());
            return CheckoutOrderMapper.toResponse(paid);
        }
        if (isTerminalFailure(intent)) {
            String code = PaymentDeclineMapper.toCode(intent.declineCode());
            PaymentStatusMessage message = new PaymentStatusMessage(
                    "confirm:" + intent.id(),
                    order.getId(),
                    intent.id(),
                    PaymentStatusMessage.FAILED,
                    code);
            orderPaymentSettlementService.settle(message);
            paymentStatusPublisher.publish(message);
            throw new PaymentAuthorizationFailedException(code, PaymentDeclineMapper.userMessage(code));
        }
        throw new PaymentAuthorizationFailedException("Payment was not completed");
    }

    private static boolean isTerminalFailure(StripePaymentIntent intent) {
        if (STRIPE_CANCELED.equals(intent.status())) {
            return true;
        }
        return intent.declineCode() != null && !intent.declineCode().isBlank();
    }

    private static void requireNonEmpty(Cart cart) {
        if (cart.getCartItems() == null || cart.getCartItems().isEmpty()) {
            throw new EmptyCartException("Cart is empty");
        }
    }

    private static void requireCardPayment(CheckoutRequest body) {
        if (body.paymentMethod() == null || !CARD_METHOD.equalsIgnoreCase(body.paymentMethod())) {
            throw new UnsupportedPaymentMethodException("Only card payments are supported");
        }
    }

    private void requireOrderAccess(Order order) {
        Optional<UUID> userId = authenticatedUserIdResolver.findCurrentUserId();
        if (order.getUser() != null) {
            if (userId.isEmpty() || !order.getUser().getId().equals(userId.get())) {
                throw new ResourceNotFoundException("Order not found");
            }
            return;
        }
        if (userId.isPresent()) {
            throw new ResourceNotFoundException("Order not found");
        }
    }

    private Optional<User> currentUser() {
        Optional<UUID> userId = authenticatedUserIdResolver.findCurrentUserId();
        if (userId.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(userRepository.findById(userId.get())
                .orElseThrow(() -> new ResourceNotFoundException("User not found")));
    }

    private List<ShippingMethodResponse> shippingMethods() {
        return List.of(
                new ShippingMethodResponse("standard", "Standard", checkoutProperties.getShippingStandardAmount()),
                new ShippingMethodResponse("express", "Express", checkoutProperties.getShippingExpressAmount())
        );
    }

    private List<String> normalizedCountries() {
        return checkoutProperties.getAllowedCountries().stream()
                .map(CheckoutAddressRules::normalizeCountry)
                .toList();
    }

    private static CheckoutRequest normalizedAddress(CheckoutRequest body) {
        ShippingAddressRequest address = body.shippingAddress();
        ShippingAddressRequest normalized = new ShippingAddressRequest(
                address.street(),
                address.city(),
                address.state(),
                address.postalCode(),
                CheckoutAddressRules.normalizeCountry(address.country())
        );
        return new CheckoutRequest(
                body.email(),
                body.firstName(),
                body.lastName(),
                body.phone(),
                normalized,
                body.shippingMethod().toLowerCase(Locale.ROOT),
                body.paymentMethod().toLowerCase(Locale.ROOT)
        );
    }
}
