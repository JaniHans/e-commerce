package backend.exception;

/**
 * Raised when checkout requests a payment method this release does not charge.
 */
public class UnsupportedPaymentMethodException extends RuntimeException {

    public UnsupportedPaymentMethodException(String message) {
        super(message);
    }
}
