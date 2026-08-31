package backend.dto.review;

import jakarta.validation.constraints.Size;

/**
 * Request body for writing the comment of an existing review.
 * <p>
 * The rating is submitted separately through {@code POST /api/reviews}; this body carries
 * only the text, so a shopper can rate from a catalog card and write the comment later.
 * A blank value clears the comment.
 * </p>
 */
public record UpdateReviewCommentRequest(
        @Size(max = 255)
        String comment
) {
}
