package backend.dto.review;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request body for creating a product review / star rating.
 */
public record CreateReviewRequest(
        @NotBlank
        @Pattern(regexp = "^[0-9]+$")
        String productId,

        @NotNull
        @Min(1)
        @Max(5)
        Integer rating,

        @Size(max = 255)
        String comment
) {
}
