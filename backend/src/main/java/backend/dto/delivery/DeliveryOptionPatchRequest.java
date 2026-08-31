package backend.dto.delivery;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record DeliveryOptionPatchRequest(
        @Size(max = 255) String label,
        @DecimalMin("0.00") BigDecimal amount,
        @Min(0) Integer estimatedDaysMin,
        @Min(0) Integer estimatedDaysMax,
        Boolean active
) {
}
