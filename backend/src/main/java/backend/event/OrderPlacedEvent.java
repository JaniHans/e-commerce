package backend.event;

import java.math.BigInteger;

/**
 * Published after a successful paid checkout commit (Stripe PaymentIntent succeeded).
 * <p>
 * Contains no email or address. {@code OrderConfirmationEmailListener} loads
 * contact details from the service layer after commit.
 * </p>
 */
public record OrderPlacedEvent(BigInteger orderId, String status) {
}
