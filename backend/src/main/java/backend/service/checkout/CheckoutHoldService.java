package backend.service.checkout;

import backend.config.CheckoutProperties;
import backend.dto.checkout.CheckoutRequest;
import backend.dto.checkout.ShippingAddressRequest;
import backend.entity.Cart;
import backend.entity.Order;
import backend.entity.Payment;
import backend.entity.User;
import backend.exception.EmptyCartException;
import backend.exception.ResourceNotFoundException;
import backend.exception.UnsupportedPaymentMethodException;
import backend.messaging.PaymentStatusMessage;
import backend.repository.OrderRepository;
import backend.repository.UserRepository;
import backend.security.AuthenticatedUserIdResolver;
import backend.security.RefreshTokenGenerator;
import backend.service.address.AddressValidationService;
import backend.service.cart.CartService;
import backend.service.delivery.DeliveryOptionService;
import backend.service.inventory.InventoryStockService;
import backend.service.payment.OrderPaymentSettlementService;
import backend.service.payment.StripePaymentIntent;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Short database transactions around stock hold, PaymentIntent attach, and abort.
 * Stripe HTTP stays outside these methods so product row locks are not held for the API call.
 */
@Slf4j
@Service
public class CheckoutHoldService {

    static final String CARD_METHOD = "card";

    private final CartService cartService;
    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final CheckoutOrderFactory checkoutOrderFactory;
    private final AddressValidationService addressValidationService;
    private final CheckoutProperties checkoutProperties;
    private final AuthenticatedUserIdResolver authenticatedUserIdResolver;
    private final InventoryStockService inventoryStockService;
    private final OrderPaymentSettlementService orderPaymentSettlementService;
    private final DeliveryOptionService deliveryOptionService;

    public CheckoutHoldService(
            CartService cartService,
            UserRepository userRepository,
            OrderRepository orderRepository,
            CheckoutOrderFactory checkoutOrderFactory,
            AddressValidationService addressValidationService,
            CheckoutProperties checkoutProperties,
            AuthenticatedUserIdResolver authenticatedUserIdResolver,
            InventoryStockService inventoryStockService,
            OrderPaymentSettlementService orderPaymentSettlementService,
            DeliveryOptionService deliveryOptionService) {
        this.cartService = cartService;
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
        this.checkoutOrderFactory = checkoutOrderFactory;
        this.addressValidationService = addressValidationService;
        this.checkoutProperties = checkoutProperties;
        this.authenticatedUserIdResolver = authenticatedUserIdResolver;
        this.inventoryStockService = inventoryStockService;
        this.orderPaymentSettlementService = orderPaymentSettlementService;
        this.deliveryOptionService = deliveryOptionService;
    }

    /**
     * Locks the cart, writes a pending order, holds stock, and clears line items.
     */
    @Transactional
    public HeldCheckout hold(
            CheckoutRequest body,
            HttpServletRequest request,
            HttpServletResponse response) {
        Cart cart = cartService.requireLockedCart(request, response);
        requireNonEmpty(cart);
        requireCardPayment(body);
        CheckoutStockChecker.requirePurchasable(cart.getCartItems());
        CheckoutRequest normalized = normalizedAddress(body);
        CheckoutAddressRules.requireSyntacticValid(normalized, checkoutProperties);
        addressValidationService.validate(normalized.shippingAddress());
        BigDecimal shippingAmount = deliveryOptionService.amountForActive(normalized.shippingMethod());
        BigDecimal subtotal = OrderTotals.subtotal(cart.getCartItems());
        BigDecimal total = OrderTotals.total(subtotal, shippingAmount);
        User user = currentUser().orElse(null);
        Order order = checkoutOrderFactory.create(cart, normalized, user, shippingAmount, total);
        String guestAccessToken = null;
        if (user == null) {
            byte[] tokenBytes = RefreshTokenGenerator.refreshToken();
            guestAccessToken = RefreshTokenGenerator.transportToken(tokenBytes);
            order.setCheckoutAccessTokenHash(RefreshTokenGenerator.hashToken(tokenBytes));
        }
        Order saved = orderRepository.save(order);
        orderRepository.flush();
        inventoryStockService.decrementForCartItems(cart.getCartItems());
        cartService.clearLineItems(cart);
        log.info("Checkout hold created [orderId={}, cartId={}]", saved.getId(), cart.getId());
        return new HeldCheckout(saved.getId(), total, saved.getUser() == null, guestAccessToken);
    }

    /**
     * Stores the Stripe PaymentIntent id on the pending payment.
     */
    @Transactional
    public Order attachPaymentIntent(BigInteger orderId, StripePaymentIntent intent) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        Payment payment = order.getPayment();
        if (payment == null) {
            throw new ResourceNotFoundException("Order not found");
        }
        payment.setProviderReference(intent.id());
        payment.setUpdatedAt(Instant.now());
        order.setUpdatedAt(Instant.now());
        return orderRepository.save(order);
    }

    /**
     * Releases the hold when Stripe create/attach fails. Restores stock and cart lines
     * inside settlement.
     */
    @Transactional
    public void abortHold(BigInteger orderId, String paymentIntentId) {
        PaymentStatusMessage message = new PaymentStatusMessage(
                "abort:" + orderId,
                orderId,
                paymentIntentId,
                PaymentStatusMessage.CANCELED,
                null);
        OrderPaymentSettlementService.Outcome outcome = orderPaymentSettlementService.settle(message);
        log.info("Checkout hold aborted [orderId={}, outcome={}]", orderId, outcome);
    }

    private Optional<User> currentUser() {
        Optional<UUID> userId = authenticatedUserIdResolver.findCurrentUserId();
        if (userId.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(userRepository.findById(userId.get())
                .orElseThrow(() -> new ResourceNotFoundException("User not found")));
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
