package backend.exception;

/**
 * Raised when Stripe reports that the PaymentIntent is not succeeded.
 */
public class PaymentAuthorizationFailedException extends RuntimeException {

    public PaymentAuthorizationFailedException(String message) {
        super(message);
    }
}
