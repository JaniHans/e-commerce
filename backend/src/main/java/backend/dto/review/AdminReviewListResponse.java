package backend.dto.review;

import java.util.List;

public record AdminReviewListResponse(
        List<AdminReviewResponse> items,
        int page,
        int size,
        long totalItems,
        int totalPages
) {
}
