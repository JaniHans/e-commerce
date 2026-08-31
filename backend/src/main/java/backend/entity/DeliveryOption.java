package backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * A shipping method that checkout can offer and that historical orders can still resolve by code.
 * <p>
 * Rows are deactivated rather than deleted so past orders keep a matching method.
 * </p>
 */
@Entity
@Getter
@Setter
@Table(name = "delivery_option")
public class DeliveryOption {

    @Id
    @SequenceGenerator(name = "delivery_option_id_generator", sequenceName = "delivery_option_id_seq", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "delivery_option_id_generator")
    private Long id;

    @Column(nullable = false, unique = true, length = 32)
    private String code;

    @Column(nullable = false)
    private String label;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "estimated_days_min", nullable = false)
    private int estimatedDaysMin;

    @Column(name = "estimated_days_max", nullable = false)
    private int estimatedDaysMax;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
