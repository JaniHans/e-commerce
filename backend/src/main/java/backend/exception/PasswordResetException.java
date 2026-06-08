package backend.exception;

public class PasswordResetException extends RuntimeException {

    public PasswordResetException(String message) {
        super(message);
    }

    public static PasswordResetException invalidOrExpired() {
        return new PasswordResetException("Password reset link is invalid or expired");
    }
}
