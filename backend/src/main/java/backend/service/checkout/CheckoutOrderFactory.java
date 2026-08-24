package backend.service.checkout;

import backend.dto.checkout.CheckoutRequest;
import backend.dto.checkout.ShippingAddressRequest;
import backend.entity.Cart;
import backend.entity.CartItem;
import backend.entity.GuestUser;
import backend.entity.Order;
import backend.entity.OrderCustomerDetails;
import backend.entity.OrderItem;
import backend.entity.OrderShippingAddress;
import backend.entity.Payment;
import backend.entity.Product;
import backend.entity.User;
import backend.repository.GuestUserRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;

/**
 * Builds the order aggregate for a single checkout transaction.
 * <p>
 * Does not write {@code Profile} or {@code app_user.address}. Stock is decremented by
 * {@code InventoryStockService} in the same checkout transaction.
 * </p>
 */
@Component
public class CheckoutOrderFactory {

    public static final String ORDER_PENDING = "pending";
    public static final String ORDER_PAID = "paid";
    public static final String ORDER_SHIPPED = "shipped";
    public static final String ORDER_DELIVERED = "delivered";
    public static final String ORDER_CANCELLED = "cancelled";
    public static final String PAYMENT_PENDING = "pending";
    public static final String PAYMENT_SUCCEEDED = "succeeded";
    public static final String PAYMENT_FAILED = "failed";
    public static final String PAYMENT_REFUNDED = "refunded";
    public static final String PROVIDER_STRIPE = "stripe";
    public static final String ACTOR_USER = "USER";
    public static final String ACTOR_ADMIN = "ADMIN";
    public static final String ACTOR_SYSTEM = "SYSTEM";

    private final GuestUserRepository guestUserRepository;

    public CheckoutOrderFactory(GuestUserRepository guestUserRepository) {
        this.guestUserRepository = guestUserRepository;
    }

    /**
     * Creates a pending order, PII snapshots, line items, and pending payment.
     *
     * @param cart           non-empty cart
     * @param request        validated checkout body
     * @param user           signed-in user, or {@code null} for guests
     * @param shippingAmount configured shipping price
     * @param total          subtotal + shipping
     * @return unsaved order graph (guest user is persisted first when needed)
     */
    public Order create(Cart cart, CheckoutRequest request, User user, BigDecimal shippingAmount, BigDecimal total) {
        Instant now = Instant.now();
        Order order = new Order();
        order.setStatus(ORDER_PENDING);
        order.setCreatedAt(now);
        order.setUpdatedAt(now);
        order.setShippingMethod(request.shippingMethod().toLowerCase(Locale.ROOT));
        order.setShippingAmount(shippingAmount);
        attachOwner(order, request, user, now);
        if (user == null) {
            order.setGuestCartToken(cart.getGuestToken());
        }
        attachPayment(order, total, now);
        attachCustomerDetails(order, request);
        attachShippingAddress(order, request);
        attachItems(order, cart, now);
        order.addStatusEvent(ORDER_PENDING, ACTOR_SYSTEM, now, null);
        return order;
    }

    private void attachOwner(Order order, CheckoutRequest request, User user, Instant now) {
        if (user != null) {
            order.setUser(user);
            return;
        }
        GuestUser guest = new GuestUser();
        guest.setEmail(request.email());
        guest.setFirstName(request.firstName());
        guest.setLastName(request.lastName());
        guest.setCreatedAt(now);
        order.setGuestUser(guestUserRepository.save(guest));
    }

    private static void attachPayment(Order order, BigDecimal total, Instant now) {
        Payment payment = new Payment();
        payment.setAmount(total);
        payment.setProvider(PROVIDER_STRIPE);
        payment.setStatus(PAYMENT_PENDING);
        payment.setCreatedAt(now);
        payment.setUpdatedAt(now);
        payment.setOrder(order);
        order.setPayment(payment);
    }

    private static void attachCustomerDetails(Order order, CheckoutRequest request) {
        OrderCustomerDetails details = new OrderCustomerDetails();
        details.setOrder(order);
        details.setEmail(request.email());
        details.setFirstName(request.firstName());
        details.setLastName(request.lastName());
        details.setPhone(request.phone());
        order.setCustomerDetails(details);
    }

    private static void attachShippingAddress(Order order, CheckoutRequest request) {
        ShippingAddressRequest source = request.shippingAddress();
        OrderShippingAddress snapshot = new OrderShippingAddress();
        snapshot.setOrder(order);
        snapshot.setStreet(source.street());
        snapshot.setCity(source.city());
        snapshot.setState(source.state());
        snapshot.setPostalCode(source.postalCode());
        snapshot.setCountry(CheckoutAddressRules.normalizeCountry(source.country()));
        snapshot.setPhone(request.phone());
        order.setShippingAddress(snapshot);
    }

    private static void attachItems(Order order, Cart cart, Instant now) {
        for (CartItem cartItem : cart.getCartItems()) {
            Product product = cartItem.getProduct();
            OrderItem line = new OrderItem();
            line.setOrder(order);
            line.setProduct(product);
            line.setName(product != null ? product.getName() : cartItem.getName());
            line.setQuantity(cartItem.getQuantity());
            line.setUnitPriceAtPurchase(product != null ? product.getPrice() : cartItem.getUnitPriceAtPurchase());
            line.setCreatedAt(now);
            line.setUpdatedAt(now);
            line.setDiscountApplied(false);
            order.getOrderItems().add(line);
        }
    }
}
