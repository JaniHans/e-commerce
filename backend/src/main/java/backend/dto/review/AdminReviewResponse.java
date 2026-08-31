package backend.dto.review;

import java.time.Instant;

/**
 * Admin moderation row, including the current status and author login identifier.
 */
public record AdminReviewResponse(
        String id,
        String productId,
        int rating,
        String comment,
        Instant createdAt,
        String moderationStatus,
        String authorUserId,
        String authorEmail
) {
}
