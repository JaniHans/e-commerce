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

    /**
     * Guest cart cookie token at checkout. Null for signed-in orders.
     * Lets settlement restore the guest cart without an HTTP request.
     */
    @Column(name = "guest_cart_token")
    private UUID guestCartToken;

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
}
