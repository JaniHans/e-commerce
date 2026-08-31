package backend.dto.review;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Moderation status transition. Allowed values: {@code pending}, {@code approved}, {@code rejected}.
 */
public record AdminReviewPatchRequest(
        @NotBlank @Size(max = 16) String moderationStatus
) {
}
