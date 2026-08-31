package backend.exception;

/**
 * Raised when a role change would leave the platform without any {@code ADMIN}.
 */
public class LastAdminRemovalException extends RuntimeException {

    public static final String CODE = "LAST_ADMIN_REMOVAL";

    public LastAdminRemovalException() {
        super("Cannot remove the last remaining admin");
    }
}
