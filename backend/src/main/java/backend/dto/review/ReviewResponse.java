package backend.dto.review;

import java.time.Instant;

/**
 * Review payload returned after a successful create.
 */
public record ReviewResponse(
        String id,
        String productId,
        int rating,
        String comment,
        Instant createdAt
) {
}
