package backend.exception;

/**
 * Raised when a shopper tries to cancel an order that is no longer {@code pending}.
 */
public class OrderNotCancellableException extends RuntimeException {

    public static final String CODE = "ORDER_NOT_CANCELLABLE";

    public OrderNotCancellableException() {
        super("This order can no longer be cancelled");
    }
}
