package backend.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Placed order header. Holds non-PII fields used for later list filters.
 * <p>
 * Contact and street address live in dedicated 1:1 tables so SC-11.0 can
 * encrypt them without blocking {@code status}/{@code created_at} queries.
 * </p>
 */
@Entity
@Getter
@Setter
@Table(name = "customer_order")
public class Order {

    @Id
    @SequenceGenerator(
            name = "customer_order_id_generator",
            sequenceName = "customer_order_seq",
            allocationSize = 50)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "customer_order_id_generator")
    private BigInteger id;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "shipping_method", nullable = false, length = 32)
    private String shippingMethod;

    @Column(name = "shipping_amount", nullable = false)
    private BigDecimal shippingAmount;

    @Column(name = "tracking_number", length = 64)
    private String trackingNumber;

    /**
     * Admin-chosen fulfilment window when the order is marked shipped.
     * Allow-listed values: {@code 1-3 days}, {@code 4-6 days}, {@code 1 week}.
     */
    @Column(name = "estimated_delivery_window", length = 32)
    private String estimatedDeliveryWindow;

    /**
     * Guest cart cookie token at checkout. Null for signed-in orders.
     * Lets settlement restore the guest cart without an HTTP request.
     */
    @Column(name = "guest_cart_token")
    private UUID guestCartToken;

    /**
     * SHA-256 hash of the guest confirm cookie token. Null for signed-in orders.
     */
    @Column(name = "checkout_access_token_hash", length = 64)
    private String checkoutAccessTokenHash;

    @OneToMany(fetch = FetchType.LAZY, mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> orderItems = new ArrayList<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "guest_user_id")
    private GuestUser guestUser;

    @OneToOne(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    @JoinColumn(name = "payment_id")
    private Payment payment;

    @OneToOne(mappedBy = "order", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    private OrderCustomerDetails customerDetails;

    @OneToOne(mappedBy = "order", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    private OrderShippingAddress shippingAddress;

    @OneToMany(fetch = FetchType.LAZY, mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderStatusEvent> statusEvents = new ArrayList<>();

    /**
     * Appends a timeline row. Caller must persist the order graph.
     *
     * @param status    allow-listed order status
     * @param actor     {@code USER}, {@code ADMIN}, or {@code SYSTEM}
     * @param occurredAt event time
     * @param note      optional note (tracking, refund reason)
     */
    public void addStatusEvent(String status, String actor, Instant occurredAt, String note) {
        OrderStatusEvent event = new OrderStatusEvent();
        event.setOrder(this);
        event.setStatus(status);
        event.setActor(actor);
        event.setOccurredAt(occurredAt);
        event.setNote(note);
        if (statusEvents == null) {
            statusEvents = new ArrayList<>();
        }
        statusEvents.add(event);
    }
}
