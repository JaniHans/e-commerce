package backend.entity;

import backend.security.crypto.EncryptedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;

/**
 * Payment record for an order. SC-8.0 stores method name and {@code pending} status.
 * <p>
 * No PAN/CVV columns. {@code providerReference} is reserved for Stripe PaymentIntent
 * ids in SC-9.0 and will be encrypted in SC-11.0.
 * </p>
 */
@Entity
@Getter
@Setter
@Table(name = "payment")
public class Payment {

    @Id
    @SequenceGenerator(name = "payment_id_generator", sequenceName = "payment_id_seq", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "payment_id_generator")
    private BigInteger id;

    @OneToOne(mappedBy = "payment")
    private Order order;

    @Column(name = "amount")
    private BigDecimal amount;

    @Column(name = "provider")
    private String provider;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "provider_reference", length = 1024)
    private String providerReference;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;
}
