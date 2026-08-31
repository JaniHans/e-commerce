package backend.dto.review;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body for an ADMIN store comment on a product, or a reply to a customer review.
 */
public record StaffCommentRequest(
        @NotBlank @Size(max = 2000) String body
) {
}
