package backend.dto.review;

import java.util.List;

/**
 * One page of customer reviews plus product-level store comments for that product.
 */
public record ProductReviewPageResponse(
        List<ReviewSummaryResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        List<StaffCommentResponse> staffComments
) {
}
