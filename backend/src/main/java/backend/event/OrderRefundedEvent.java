package backend.event;

import java.math.BigInteger;

/**
 * Published after the first transition to a refunded payment on a cancelled order.
 * Contains no email or address.
 */
public record OrderRefundedEvent(BigInteger orderId, String status) {
}
