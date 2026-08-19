package backend.event;

import java.math.BigInteger;

/**
 * Published after the first transition to a cancelled order caused by payment failure.
 * Contains no email or address.
 */
public record OrderPaymentFailedEvent(BigInteger orderId, String status) {
}
