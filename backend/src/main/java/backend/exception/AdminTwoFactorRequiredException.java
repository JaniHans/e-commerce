package backend.exception;

/**
 * Raised when an authenticated {@code ADMIN} calls {@code /api/admin/**} without a completed TOTP enrolment.
 */
public class AdminTwoFactorRequiredException extends RuntimeException {

    public static final String CODE = "ADMIN_2FA_REQUIRED";

    public AdminTwoFactorRequiredException() {
        super("Admin two-factor enrollment is required");
    }
}
