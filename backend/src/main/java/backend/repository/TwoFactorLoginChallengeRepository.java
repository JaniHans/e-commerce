package backend.repository;

import backend.entity.TwoFactorLoginChallenge;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * Persistence access for short-lived {@link TwoFactorLoginChallenge} correlators.
 */
public interface TwoFactorLoginChallengeRepository extends JpaRepository<TwoFactorLoginChallenge, UUID> {

    Optional<TwoFactorLoginChallenge> findByChallengeHash(String challengeHash);
}
