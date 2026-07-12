package backend.exception;

/**
 * Signals that the pending 2FA login challenge (the correlator minted after the first
 * factor) could not be verified.
 * <p>
 * Deliberately carries a single generic message and maps to {@code 401 Unauthorized}
 * regardless of whether the challenge itself (missing/expired/consumed/exhausted) or the
 * supplied code was invalid, per OWASP guidance against letting an authentication failure
 * response reveal which part of the check failed.
 * </p>
 */
public class TwoFactorChallengeException extends TwoFactorException {

    private static final String GENERIC_MESSAGE = "Invalid or expired two-factor verification";

    private TwoFactorChallengeException() {
        super(GENERIC_MESSAGE);
    }

    public static TwoFactorChallengeException invalidChallenge() {
        return new TwoFactorChallengeException();
    }

    public static TwoFactorChallengeException invalidCode() {
        return new TwoFactorChallengeException();
    }
}
