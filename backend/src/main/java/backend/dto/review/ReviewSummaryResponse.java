package backend.dto.review;

import java.time.Instant;

/**
 * One review as rendered in a public product review list.
 *
 * @param authorDisplayName the account username, never the email, so the public list carries no PII
 */
public record ReviewSummaryResponse(
        String id,
        String productId,
        int rating,
        String comment,
        Instant createdAt,
        String authorDisplayName,
        int helpfulCount,
        boolean votedByCurrentUser
) {
}
