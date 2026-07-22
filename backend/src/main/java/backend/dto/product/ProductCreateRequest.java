package backend.dto.product;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ProductCreateRequest(
        @NotBlank @Size(max = 255) String name,
        @NotEmpty @Size(max = 2000) String description,
        @NotNull @DecimalMin("0.0") BigDecimal price,
        @NotNull @Min(0) Long stockQuantity,
        @NotBlank @Size(max = 255) String brand,
        @NotNull @Min(0) Integer weightGrams,
        @Min(0) Integer lengthMm,
        @Min(0) Integer widthMm,
        @Min(0) Integer heightMm,
        Long categoryId,
        @NotBlank @Size(max = 512) String imageKey
) {
}
