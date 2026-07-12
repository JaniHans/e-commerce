package backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/**
 * Single-use recovery code that lets a user complete the second factor when the
 * primary authenticator is unavailable.
 * <p>
 * Only the hash of a code is persisted; the raw code is shown to the user exactly
 * once at generation time. A code is considered spent once {@code usedAt} is set.
 * </p>
 */
@Entity
@Getter
@Setter
@Table(name = "two_factor_recovery_code")
public class TwoFactorRecoveryCode {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String codeHash;

    private Instant usedAt;
    private Instant createdAt;
}
