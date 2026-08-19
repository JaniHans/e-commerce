package backend.exception;

/**
 * Raised when a Stripe webhook payload or signature is invalid.
 */
public class InvalidStripeWebhookException extends RuntimeException {

    public InvalidStripeWebhookException(String message) {
        super(message);
    }

    public InvalidStripeWebhookException(String message, Throwable cause) {
        super(message, cause);
    }
}
