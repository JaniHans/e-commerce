package backend.dto.review;

import java.time.Instant;

/**
 * Public store-staff comment. The author email is never exposed.
 *
 * @param reviewId null when the comment is attached to the product rather than one review
 */
public record StaffCommentResponse(
        String id,
        String productId,
        String reviewId,
        String body,
        String authorDisplayName,
        Instant createdAt
) {
}
