package backend.service.checkout;

import backend.config.CheckoutProperties;
import backend.config.StripeProperties;
import backend.dto.checkout.CheckoutRequest;
import backend.dto.checkout.CheckoutSessionResponse;
import backend.dto.checkout.OrderResponse;
import backend.dto.checkout.ShippingMethodResponse;
import backend.dto.delivery.DeliveryOptionResponse;
import backend.entity.Cart;
import backend.entity.Order;
import backend.entity.Payment;
import backend.entity.User;
import backend.exception.PaymentAuthorizationFailedException;
import backend.exception.ResourceNotFoundException;
import backend.messaging.AfterCommitPaymentStatus;
import backend.messaging.PaymentStatusMessage;
import backend.messaging.PaymentStatusPublisher;
import backend.repository.OrderRepository;
import backend.repository.UserRepository;
import backend.security.AuthenticatedUserIdResolver;
import backend.security.RefreshTokenGenerator;
import backend.service.cart.CartService;
import backend.service.delivery.DeliveryOptionService;
import backend.service.payment.OrderPaymentSettlementService;
import backend.service.payment.PaymentDeclineMapper;
import backend.service.payment.StripePaymentClient;
import backend.service.payment.StripePaymentIntent;
import jakarta.persistence.EntityManager;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * One-page checkout: session prefill, pending order + Stripe PaymentIntent,
 * and confirmation after Stripe.js {@code confirmPayment}.
 */
@Slf4j
@Service
public class CheckoutService {

    static final String STRIPE_SUCCEEDED = "succeeded";
    static final String STRIPE_CANCELED = "canceled";

    private final CartService cartService;
    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final CheckoutProperties checkoutProperties;
    private final StripeProperties stripeProperties;
    private final AuthenticatedUserIdResolver authenticatedUserIdResolver;
    private final StripePaymentClient stripePaymentClient;
    private final OrderPaymentSettlementService orderPaymentSettlementService;
    private final PaymentStatusPublisher paymentStatusPublisher;
    private final CheckoutGuestOrderCookieService checkoutGuestOrderCookieService;
    private final CheckoutHoldService checkoutHoldService;
    private final EntityManager entityManager;
    private final DeliveryOptionService deliveryOptionService;

    public CheckoutService(
            CartService cartService,
            UserRepository userRepository,
            OrderRepository orderRepository,
            CheckoutProperties checkoutProperties,
            StripeProperties stripeProperties,
            AuthenticatedUserIdResolver authenticatedUserIdResolver,
            StripePaymentClient stripePaymentClient,
            OrderPaymentSettlementService orderPaymentSettlementService,
            PaymentStatusPublisher paymentStatusPublisher,
            CheckoutGuestOrderCookieService checkoutGuestOrderCookieService,
            CheckoutHoldService checkoutHoldService,
            EntityManager entityManager,
            DeliveryOptionService deliveryOptionService) {
        this.cartService = cartService;
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
        this.checkoutProperties = checkoutProperties;
        this.stripeProperties = stripeProperties;
        this.authenticatedUserIdResolver = authenticatedUserIdResolver;
        this.stripePaymentClient = stripePaymentClient;
        this.orderPaymentSettlementService = orderPaymentSettlementService;
        this.paymentStatusPublisher = paymentStatusPublisher;
        this.checkoutGuestOrderCookieService = checkoutGuestOrderCookieService;
        this.checkoutHoldService = checkoutHoldService;
        this.entityManager = entityManager;
        this.deliveryOptionService = deliveryOptionService;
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
     * Holds stock in a short transaction, then creates a Stripe PaymentIntent without
     * holding product row locks. Cart is cleared in the hold; abort restores it.
     */
    public OrderResponse placeOrder(
            CheckoutRequest body,
            HttpServletRequest request,
            HttpServletResponse response) {
        HeldCheckout held = checkoutHoldService.hold(body, request, response);
        if (held.guest()) {
            checkoutGuestOrderCookieService.writeToken(held.guestAccessToken(), response);
        }
        String paymentIntentId = null;
        try {
            StripePaymentIntent intent = stripePaymentClient.createPaymentIntent(held.orderId(), held.total());
            paymentIntentId = intent.id();
            Order attached = checkoutHoldService.attachPaymentIntent(held.orderId(), intent);
            log.info("Order placed [orderId={}, status={}, paymentIntentId={}]",
                    attached.getId(), attached.getStatus(), intent.id());
            return CheckoutOrderMapper.toResponse(attached, intent.clientSecret(), deliveryFor(attached));
        } catch (RuntimeException exception) {
            cancelCreatedIntent(paymentIntentId);
            checkoutHoldService.abortHold(held.orderId(), paymentIntentId);
            throw exception;
        }
    }

    /**
     * Marks the order paid only when Stripe retrieve reports {@code succeeded}.
     * {@code canceled} restores stock. A card decline keeps the order pending so the
     * shopper can retry the same PaymentIntent.
     */
    @Transactional(noRollbackFor = PaymentAuthorizationFailedException.class)
    public OrderResponse confirmPayment(
            BigInteger orderId,
            HttpServletRequest request,
            HttpServletResponse response) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        requireOrderAccess(order, request);
        Payment payment = order.getPayment();
        if (payment == null) {
            throw new PaymentAuthorizationFailedException("Payment has not been initialized");
        }
        if (CheckoutOrderFactory.ORDER_PAID.equals(order.getStatus())
                && CheckoutOrderFactory.PAYMENT_SUCCEEDED.equals(payment.getStatus())) {
            return CheckoutOrderMapper.toResponse(order, deliveryFor(order));
        }
        if (CheckoutOrderFactory.ORDER_CANCELLED.equals(order.getStatus())
                && CheckoutOrderFactory.PAYMENT_FAILED.equals(payment.getStatus())) {
            throw new PaymentAuthorizationFailedException(
                    PaymentDeclineMapper.PAYMENT_FAILED,
                    PaymentDeclineMapper.userMessage(PaymentDeclineMapper.PAYMENT_FAILED));
        }
        if (payment.getProviderReference() == null || payment.getProviderReference().isBlank()) {
            throw new PaymentAuthorizationFailedException("Payment has not been initialized");
        }
        StripePaymentIntent intent = stripePaymentClient.retrievePaymentIntent(payment.getProviderReference());
        if (STRIPE_SUCCEEDED.equals(intent.status())) {
            PaymentStatusMessage message = new PaymentStatusMessage(
                    "confirm:" + intent.id(),
                    order.getId(),
                    intent.id(),
                    PaymentStatusMessage.SUCCEEDED,
                    null);
            OrderPaymentSettlementService.Outcome outcome = orderPaymentSettlementService.settle(message);
            if (outcome.isApplied()) {
                AfterCommitPaymentStatus.publish(paymentStatusPublisher, message);
            }
            entityManager.clear();
            Order paid = orderRepository.findById(order.getId()).orElse(order);
            log.info("Payment confirmed [orderId={}, paymentIntentId={}]", paid.getId(), intent.id());
            return CheckoutOrderMapper.toResponse(paid, deliveryFor(paid));
        }
        if (isTerminalFailure(intent)) {
            String code = PaymentDeclineMapper.toCode(intent.declineCode());
            PaymentStatusMessage message = new PaymentStatusMessage(
                    "confirm:" + intent.id(),
                    order.getId(),
                    intent.id(),
                    PaymentStatusMessage.CANCELED,
                    code);
            OrderPaymentSettlementService.Outcome outcome = orderPaymentSettlementService.settle(message);
            if (outcome.isApplied()) {
                AfterCommitPaymentStatus.publish(paymentStatusPublisher, message);
            }
            throw new PaymentAuthorizationFailedException(code, PaymentDeclineMapper.userMessage(code));
        }
        if (intent.declineCode() != null && !intent.declineCode().isBlank()) {
            String code = PaymentDeclineMapper.toCode(intent.declineCode());
            throw new PaymentAuthorizationFailedException(code, PaymentDeclineMapper.userMessage(code));
        }
        throw new PaymentAuthorizationFailedException(
                PaymentDeclineMapper.PAYMENT_INCOMPLETE,
                PaymentDeclineMapper.userMessage(PaymentDeclineMapper.PAYMENT_INCOMPLETE));
    }

    private void cancelCreatedIntent(String paymentIntentId) {
        if (paymentIntentId == null || paymentIntentId.isBlank()) {
            return;
        }
        try {
            stripePaymentClient.cancelPaymentIntent(paymentIntentId);
        } catch (RuntimeException exception) {
            log.warn("Could not cancel PaymentIntent after failed attach [paymentIntentId={}]",
                    paymentIntentId, exception);
        }
    }

    private static boolean isTerminalFailure(StripePaymentIntent intent) {
        return STRIPE_CANCELED.equals(intent.status());
    }

    private void requireOrderAccess(Order order, HttpServletRequest request) {
        Optional<UUID> userId = authenticatedUserIdResolver.findCurrentUserId();
        if (order.getUser() != null) {
            if (userId.isEmpty() || !order.getUser().getId().equals(userId.get())) {
                throw new ResourceNotFoundException("Order not found");
            }
            return;
        }
        Optional<String> cookieToken = checkoutGuestOrderCookieService.readToken(request);
        String storedHash = order.getCheckoutAccessTokenHash();
        if (cookieToken.isEmpty() || storedHash == null || storedHash.isBlank()) {
            throw new ResourceNotFoundException("Order not found");
        }
        if (!accessTokenMatches(cookieToken.get(), storedHash)) {
            throw new ResourceNotFoundException("Order not found");
        }
    }

    private static boolean accessTokenMatches(String transportToken, String storedHash) {
        try {
            byte[] tokenBytes = RefreshTokenGenerator.transportedTokenToBytes(transportToken);
            String cookieHash = RefreshTokenGenerator.hashToken(tokenBytes);
            return MessageDigest.isEqual(
                    cookieHash.getBytes(StandardCharsets.UTF_8),
                    storedHash.getBytes(StandardCharsets.UTF_8));
        } catch (IllegalArgumentException exception) {
            return false;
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
        return deliveryOptionService.listActiveShippingMethods();
    }

    private DeliveryOptionResponse deliveryFor(Order order) {
        return deliveryOptionService.findIncludingInactive(order.getShippingMethod()).orElse(null);
    }

    private List<String> normalizedCountries() {
        return checkoutProperties.getAllowedCountries().stream()
                .map(CheckoutAddressRules::normalizeCountry)
                .toList();
    }
}
