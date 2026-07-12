package backend.repository;

import backend.entity.TwoFactorRecoveryCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

/**
 * Persistence access for single-use {@link TwoFactorRecoveryCode} rows.
 */
public interface TwoFactorRecoveryCodeRepository extends JpaRepository<TwoFactorRecoveryCode, UUID> {

    Optional<TwoFactorRecoveryCode> findByUserIdAndCodeHashAndUsedAtIsNull(UUID userId, String codeHash);

    /**
     * Deletes all previously issued recovery codes for a user.
     * <p>
     * Used when regenerating codes so old unused codes are invalidated.
     * </p>
     *
     * @param userId the owning user id
     * @return the number of deleted rows
     */
    @Modifying
    @Query("delete from TwoFactorRecoveryCode rc where rc.user.id = :userId")
    int deleteAllForUser(@Param("userId") UUID userId);
}
