package backend.service.twofactor;

import backend.repository.TwoFactorLoginChallengeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Periodically removes expired {@code two_factor_login_challenge} rows.
 * <p>
 * The challenge table is short-lived by design (single-use, minute-scale TTL), but without
 * cleanup it grows unbounded since expired rows are never otherwise deleted. This is a
 * housekeeping concern only: an expired row is already rejected by
 * {@link TwoFactorChallengeService#verifyAndConsume(String, String)} regardless of whether it
 * has been physically deleted yet.
 * </p>
 */
@Component
public class TwoFactorChallengeCleanupTask {

    private static final Logger logger = LoggerFactory.getLogger(TwoFactorChallengeCleanupTask.class);

    private final TwoFactorLoginChallengeRepository challengeRepository;

    public TwoFactorChallengeCleanupTask(TwoFactorLoginChallengeRepository challengeRepository) {
        this.challengeRepository = challengeRepository;
    }

    @Scheduled(fixedDelay = 15, timeUnit = java.util.concurrent.TimeUnit.MINUTES, initialDelay = 15)
    @Transactional
    public void deleteExpiredChallenges() {
        int deleted = challengeRepository.deleteExpired(Instant.now());
        if (deleted > 0) {
            logger.info("Deleted {} expired 2FA login challenge(s)", deleted);
        }
    }
}
