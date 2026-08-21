package backend.exception;

/**
 * Raised when an admin status transition is not allowed.
 */
public class OrderStatusConflictException extends RuntimeException {

    public static final String CODE = "ORDER_STATUS_CONFLICT";

    public OrderStatusConflictException() {
        super("This order status cannot be changed");
    }
}
