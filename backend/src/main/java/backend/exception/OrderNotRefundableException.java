package backend.exception;

/**
 * Raised when a refund is requested for an order that is not {@code paid}.
 */
public class OrderNotRefundableException extends RuntimeException {

    public static final String CODE = "ORDER_NOT_REFUNDABLE";

    public OrderNotRefundableException() {
        super("This order cannot be refunded");
    }
}
