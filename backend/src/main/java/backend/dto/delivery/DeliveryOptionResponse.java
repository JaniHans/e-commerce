package backend.dto.delivery;

import java.math.BigDecimal;
import java.time.Instant;

public record DeliveryOptionResponse(
        Long id,
        String code,
        String label,
        BigDecimal amount,
        int estimatedDaysMin,
        int estimatedDaysMax,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
}
