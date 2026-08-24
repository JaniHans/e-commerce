package backend.dto.order;

import jakarta.validation.constraints.Size;

/**
 * Admin status/tracking update. {@code status} is allow-listed in the command service.
 *
 * @param status          target order status
 * @param trackingNumber  carrier tracking id when shipping
 */
public record AdminOrderPatchRequest(
        @Size(max = 32) String status,
        @Size(max = 64) String trackingNumber
) {
}
