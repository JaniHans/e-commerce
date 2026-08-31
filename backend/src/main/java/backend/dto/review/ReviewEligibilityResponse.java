package backend.dto.review;

/**
 * Whether the caller may review one product, and why not when they may not.
 *
 * @param reason one of {@code ELIGIBLE}, {@code NOT_PURCHASED}, {@code ALREADY_REVIEWED}
 */
public record ReviewEligibilityResponse(
        String productId,
        boolean canReview,
        String reason
) {

    public static final String ELIGIBLE = "ELIGIBLE";
    public static final String NOT_PURCHASED = "NOT_PURCHASED";
    public static final String ALREADY_REVIEWED = "ALREADY_REVIEWED";
}
