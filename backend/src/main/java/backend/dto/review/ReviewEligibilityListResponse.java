package backend.dto.review;

import java.util.List;

/**
 * Batch eligibility answer, so a catalog page resolves every card in one round trip.
 */
public record ReviewEligibilityListResponse(
        List<ReviewEligibilityResponse> items
) {
}
