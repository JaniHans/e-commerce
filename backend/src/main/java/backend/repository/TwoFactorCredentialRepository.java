package backend.repository;

import backend.entity.TwoFactorCredential;
import backend.enums.TwoFactorType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * Persistence access for {@link TwoFactorCredential} rows.
 * <p>
 * The {@code existsByUserIdAndEnabledTrue} lookup lets the login flow read the
 * "2FA enabled" state directly from this table, keeping the flag off the
 * {@code User} entity and out of {@code SecurityUser}.
 * </p>
 */
public interface TwoFactorCredentialRepository extends JpaRepository<TwoFactorCredential, UUID> {

    Optional<TwoFactorCredential> findByUserIdAndType(UUID userId, TwoFactorType type);

    Optional<TwoFactorCredential> findByUserIdAndTypeAndEnabledTrue(UUID userId, TwoFactorType type);

    boolean existsByUserIdAndEnabledTrue(UUID userId);
}
