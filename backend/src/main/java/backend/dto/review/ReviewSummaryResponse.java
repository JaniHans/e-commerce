package backend.dto.review;

import java.time.Instant;
import java.util.List;

/**
 * One review as rendered in a public product review list.
 *
 * @param authorDisplayName the account username, never the email, so the public list carries no PII
 * @param staffReplies      store replies to this review; empty when none have been posted
 */
public record ReviewSummaryResponse(
        String id,
        String productId,
        int rating,
        String comment,
        Instant createdAt,
        String authorDisplayName,
        int helpfulCount,
        boolean votedByCurrentUser,
        List<StaffCommentResponse> staffReplies
) {
}
