package backend.messaging;

import java.math.BigInteger;

/**
 * Order status payload published after an admin (or system) status change.
 *
 * @param eventId         correlator (no PII)
 * @param orderId         shop order id
 * @param status          target {@code customer_order.status}
 * @param actor           {@code USER}, {@code ADMIN}, or {@code SYSTEM}
 * @param trackingNumber  optional tracking id
 */
public record OrderStatusMessage(
        String eventId,
        BigInteger orderId,
        String status,
        String actor,
        String trackingNumber
) {
}
