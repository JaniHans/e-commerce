package backend.dto.order;

import jakarta.validation.constraints.Size;

/**
 * Admin status/tracking update. {@code status} is allow-listed in the command service.
 *
 * @param status           target order status
 * @param trackingNumber   carrier tracking id when shipping
 * @param deliveryWindow   required when {@code status} is {@code shipped}: {@code 1-3 days},
 *                         {@code 4-6 days}, or {@code 1 week}
 */
public record AdminOrderPatchRequest(
        @Size(max = 32) String status,
        @Size(max = 64) String trackingNumber,
        @Size(max = 32) String deliveryWindow
) {
}
