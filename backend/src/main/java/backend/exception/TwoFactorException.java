package backend.exception;

/**
 * Signals a recoverable problem during two-factor enrollment, management, or verification.
 * <p>
 * Messages are intentionally generic so they can be surfaced to clients without leaking
 * whether a credential exists or why a code was rejected.
 * </p>
 */
public class TwoFactorException extends RuntimeException {

    public TwoFactorException(String message) {
        super(message);
    }

    public static TwoFactorException invalidCode() {
        return new TwoFactorException("Invalid or expired verification code");
    }

    public static TwoFactorException noPendingSetup() {
        return new TwoFactorException("No pending two-factor setup to confirm");
    }

    public static TwoFactorException alreadyEnabled() {
        return new TwoFactorException("Two-factor authentication is already enabled");
    }

    public static TwoFactorException notEnabled() {
        return new TwoFactorException("Two-factor authentication is not enabled");
    }

    public static TwoFactorException adminCannotDisable() {
        return new TwoFactorException("Admin accounts cannot disable two-factor authentication");
    }

    public static TwoFactorException invalidChallenge() {
        return new TwoFactorException("Invalid or expired verification challenge");
    }
}
