package backend.dto.delivery;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record DeliveryOptionCreateRequest(
        @NotBlank @Size(max = 32) String code,
        @NotBlank @Size(max = 255) String label,
        @NotNull @DecimalMin("0.00") BigDecimal amount,
        @NotNull @Min(0) Integer estimatedDaysMin,
        @NotNull @Min(0) Integer estimatedDaysMax
) {
}
