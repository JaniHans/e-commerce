package backend.service.checkout;

import backend.config.CheckoutProperties;
import backend.dto.checkout.CheckoutRequest;
import backend.dto.checkout.CheckoutSessionResponse;
import backend.dto.checkout.OrderResponse;
import backend.dto.checkout.ShippingAddressRequest;
import backend.dto.checkout.ShippingMethodResponse;
import backend.entity.Cart;
import backend.entity.Order;
import backend.entity.User;
import backend.event.OrderPlacedEvent;
import backend.exception.EmptyCartException;
import backend.exception.ResourceNotFoundException;
import backend.repository.OrderRepository;
import backend.repository.UserRepository;
import backend.security.AuthenticatedUserIdResolver;
import backend.service.address.AddressValidationService;
import backend.service.cart.CartService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * One-page checkout: session prefill and atomic order creation.
 * <p>
 * Draft orders are not written on GET. POST inserts only after syntactic and
 * Google (or stub) validation. Profile and account address are never updated.
 * </p>
 */
@Slf4j
@Service
public class CheckoutService {

    private final CartService cartService;
    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final CheckoutOrderFactory checkoutOrderFactory;
    private final AddressValidationService addressValidationService;
    private final CheckoutProperties checkoutProperties;
    private final AuthenticatedUserIdResolver authenticatedUserIdResolver;
    private final ApplicationEventPublisher eventPublisher;

    public CheckoutService(
            CartService cartService,
            UserRepository userRepository,
            OrderRepository orderRepository,
            CheckoutOrderFactory checkoutOrderFactory,
            AddressValidationService addressValidationService,
            CheckoutProperties checkoutProperties,
            AuthenticatedUserIdResolver authenticatedUserIdResolver,
            ApplicationEventPublisher eventPublisher) {
        this.cartService = cartService;
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
        this.checkoutOrderFactory = checkoutOrderFactory;
        this.addressValidationService = addressValidationService;
        this.checkoutProperties = checkoutProperties;
        this.authenticatedUserIdResolver = authenticatedUserIdResolver;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Loads cart, shipping options, and prefill. Does not insert an order.
     */
    @Transactional
    public CheckoutSessionResponse getSession(HttpServletRequest request, HttpServletResponse response) {
        Cart cart = cartService.requireCart(request, response);
        User user = currentUser().orElse(null);
        return new CheckoutSessionResponse(
                cartService.toResponse(cart),
                shippingMethods(),
                normalizedCountries(),
                CheckoutPrefillFactory.fromUser(user)
        );
    }

    /**
     * Validates the cart and address, then writes a pending order in one transaction.
     */
    @Transactional
    public OrderResponse placeOrder(
            CheckoutRequest body,
            HttpServletRequest request,
            HttpServletResponse response) {
        Cart cart = cartService.requireCart(request, response);
        requireNonEmpty(cart);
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
        cartService.clearLineItems(cart);
        log.info("Order placed [orderId={}, status={}]", saved.getId(), saved.getStatus());
        eventPublisher.publishEvent(new OrderPlacedEvent(saved.getId(), saved.getStatus()));
        return CheckoutOrderMapper.toResponse(saved);
    }

    private static void requireNonEmpty(Cart cart) {
        if (cart.getCartItems() == null || cart.getCartItems().isEmpty()) {
            throw new EmptyCartException("Cart is empty");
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
