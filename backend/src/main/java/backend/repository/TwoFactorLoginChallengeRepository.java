package backend.repository;

import backend.entity.TwoFactorLoginChallenge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence access for short-lived {@link TwoFactorLoginChallenge} correlators.
 */
public interface TwoFactorLoginChallengeRepository extends JpaRepository<TwoFactorLoginChallenge, UUID> {

    Optional<TwoFactorLoginChallenge> findByChallengeHash(String challengeHash);

    /**
     * Deletes challenge rows that expired before the given instant, regardless of whether
     * they were ever consumed. Used by the periodic cleanup task so the table does not grow
     * unbounded.
     *
     * @param before the cutoff instant; rows with {@code expiresAt} strictly before it are removed
     * @return the number of deleted rows
     */
    @Modifying
    @Query("delete from TwoFactorLoginChallenge c where c.expiresAt < :before")
    int deleteExpired(@Param("before") Instant before);
}
