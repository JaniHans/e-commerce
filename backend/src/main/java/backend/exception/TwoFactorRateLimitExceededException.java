package backend.exception;

/**
 * Signals that a client has exceeded the allowed rate of {@code /api/auth/2fa/verify} attempts.
 * <p>
 * This is defense-in-depth alongside the per-challenge {@code failureCount} cap: it bounds how
 * many verification attempts a single client IP may make regardless of which challenge id it
 * targets, mitigating brute force against many challenges/accounts from one source.
 * </p>
 */
public class TwoFactorRateLimitExceededException extends TwoFactorException {

    public TwoFactorRateLimitExceededException() {
        super("Too many verification attempts. Please try again later.");
    }
}
