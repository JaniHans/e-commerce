package backend.event;

import java.math.BigInteger;

/**
 * Published after a successful checkout commit.
 * <p>
 * Contains no email or address. SC-8.1 adds a {@code @TransactionalEventListener}
 * that loads contact details from the service layer.
 * </p>
 */
public record OrderPlacedEvent(BigInteger orderId, String status) {
}
