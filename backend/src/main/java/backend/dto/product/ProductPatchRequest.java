package backend.dto.product;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ProductPatchRequest(
        @Size(max = 255) String name,
        @Size(max = 2000) String description,
        @DecimalMin("0.0") BigDecimal price,
        @Min(0) Long stockQuantity,
        @Size(max = 255) String brand,
        @Min(0) Integer weightGrams,
        @Min(0) Integer lengthMm,
        @Min(0) Integer widthMm,
        @Min(0) Integer heightMm,
        Long categoryId,
        @Size(max = 512) String imageKey
) {
}
