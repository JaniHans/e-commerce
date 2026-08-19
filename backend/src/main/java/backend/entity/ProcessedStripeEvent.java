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

import java.math.BigInteger;
import java.time.Instant;

/**
 * Persisted Stripe webhook event id for at-most-once publish.
 */
@Entity
@Getter
@Setter
@Table(name = "processed_stripe_event")
public class ProcessedStripeEvent {

    @Id
    @SequenceGenerator(
            name = "processed_stripe_event_id_generator",
            sequenceName = "processed_stripe_event_id_seq",
            allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "processed_stripe_event_id_generator")
    private BigInteger id;

    @Column(name = "event_id", nullable = false, unique = true, length = 255)
    private String eventId;

    @Column(name = "event_type", nullable = false, length = 128)
    private String eventType;

    @Column(name = "processed_at", nullable = false)
    private Instant processedAt;
}
