package backend.entity;

import backend.enums.TwoFactorType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
 * Persistent second-factor credential bound to an application user.
 * <p>
 * The authenticator secret is never stored in plain text; {@code secretCiphertext}
 * holds the protected (encrypted) representation. A credential is created during
 * enrollment as not-yet-enabled and is only marked {@code enabled} after the user
 * confirms a first valid code.
 * </p>
 */
@Entity
@Getter
@Setter
@Table(name = "two_factor_credential")
public class TwoFactorCredential {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TwoFactorType type;

    @Column(nullable = false)
    private String secretCiphertext;

    @Column(nullable = false)
    private boolean enabled;

    private Instant verifiedAt;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant disabledAt;
}
