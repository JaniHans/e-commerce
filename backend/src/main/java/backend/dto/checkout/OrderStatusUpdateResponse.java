package backend.dto.checkout;

import java.time.Instant;

/**
 * One derived status-timeline entry on {@link OrderResponse}.
 *
 * @param status     order status at this point
 * @param occurredAt when that status was recorded
 */
public record OrderStatusUpdateResponse(
        String status,
        Instant occurredAt
) {
}
