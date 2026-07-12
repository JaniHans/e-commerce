package backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/**
 * Short-lived, single-use correlator created after a successful password (or OAuth)
 * first factor when the resolved user has 2FA enabled.
 * <p>
 * The row is the server-minted proof that the first factor passed: the verify step
 * resolves the user from {@code userId} via the stored {@code challengeHash} instead
 * of trusting any client-asserted identity. It must be short-lived, consumed once,
 * and rate-limited through {@code failureCount}.
 * </p>
 */
@Entity
@Getter
@Setter
@Table(name = "two_factor_login_challenge")
public class TwoFactorLoginChallenge {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID userId;

    @Column(nullable = false)
    private String challengeHash;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant expiresAt;

    private Instant consumedAt;

    @Column(nullable = false)
    private int failureCount;
}
