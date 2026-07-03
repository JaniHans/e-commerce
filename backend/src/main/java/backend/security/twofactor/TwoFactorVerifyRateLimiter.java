package backend.security.twofactor;

import backend.config.TwoFactorProperties;
import backend.exception.TwoFactorRateLimitExceededException;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * In-memory, per-client-IP sliding-window rate limiter for {@code /api/auth/2fa/verify}.
 * <p>
 * This is deliberately simple (no external dependency, no shared/distributed state): it bounds
 * how many verification attempts a single source IP may make in a rolling time window, as
 * defense-in-depth on top of the per-challenge {@code failureCount} cap already enforced by
 * {@code TwoFactorChallengeService}. Because state is held in memory, limits reset on restart
 * and are only enforced per application instance; that trade-off is acceptable here since the
 * per-challenge cap remains the primary control.
 * </p>
 */
@Component
public class TwoFactorVerifyRateLimiter {

    private final int maxAttempts;
    private final Duration window;
    private final ConcurrentHashMap<String, Deque<Instant>> attemptsByClient = new ConcurrentHashMap<>();

    public TwoFactorVerifyRateLimiter(TwoFactorProperties properties) {
        this.maxAttempts = properties.getVerifyRateLimitMaxAttempts();
        this.window = properties.getVerifyRateLimitWindow();
    }

    /**
     * Records an attempt for the given client key and rejects it if the client has exceeded
     * the configured attempt ceiling within the current sliding window.
     *
     * @param clientKey an identifier for the calling client (typically the remote IP)
     * @throws TwoFactorRateLimitExceededException if the client has exceeded the allowed rate
     */
    public void checkAndRecord(String clientKey) {
        Deque<Instant> attempts = attemptsByClient.computeIfAbsent(clientKey, key -> new ConcurrentLinkedDeque<>());
        Instant now = Instant.now();
        synchronized (attempts) {
            Instant cutoff = now.minus(window);
            while (!attempts.isEmpty() && attempts.peekFirst().isBefore(cutoff)) {
                attempts.pollFirst();
            }
            if (attempts.size() >= maxAttempts) {
                throw new TwoFactorRateLimitExceededException();
            }
            attempts.addLast(now);
        }
    }
}
