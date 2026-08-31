package backend.dto.review;

/**
 * Result of casting or withdrawing a helpfulness vote.
 *
 * @param helpfulCount counter after the operation
 * @param voted        whether the caller currently holds a vote on this review
 */
public record ReviewHelpfulResponse(
        String reviewId,
        int helpfulCount,
        boolean voted
) {
}
