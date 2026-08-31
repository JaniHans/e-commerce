package backend.service.review;

import backend.config.ReviewProperties;
import backend.dto.review.ReviewEligibilityListResponse;
import backend.dto.review.ReviewEligibilityResponse;
import backend.repository.ReviewRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Tells the storefront up front whether the caller may review each product, so a catalog
 * page can disable the rating control with a reason instead of letting the user discover
 * a 403 after clicking.
 */
@Service
public class ReviewEligibilityService {

    private final ReviewPurchaseVerifier purchaseVerifier;
    private final ReviewRepository reviewRepository;
    private final ReviewProperties reviewProperties;

    public ReviewEligibilityService(
            ReviewPurchaseVerifier purchaseVerifier,
            ReviewRepository reviewRepository,
            ReviewProperties reviewProperties) {
        this.purchaseVerifier = purchaseVerifier;
        this.reviewRepository = reviewRepository;
        this.reviewProperties = reviewProperties;
    }

    /**
     * Resolves eligibility for a whole catalog page in two queries, not two per product.
     *
     * @param userId     authenticated caller
     * @param productIds products on the page; duplicates are collapsed
     * @return one entry per distinct product id, in request order
     * @throws IllegalArgumentException when the batch exceeds the configured ceiling
     */
    @Transactional(readOnly = true)
    public ReviewEligibilityListResponse resolve(UUID userId, List<BigInteger> productIds) {
        Set<BigInteger> distinctIds = new LinkedHashSet<>(productIds);

        if (distinctIds.size() > reviewProperties.getMaxEligibilityBatchSize()) {
            throw new IllegalArgumentException(
                    "At most " + reviewProperties.getMaxEligibilityBatchSize() + " product ids per request");
        }
        if (distinctIds.isEmpty()) {
            return new ReviewEligibilityListResponse(List.of());
        }

        Set<BigInteger> purchased = purchaseVerifier.purchasedProductIds(userId, distinctIds);
        Set<BigInteger> alreadyReviewed =
                new HashSet<>(reviewRepository.findReviewedProductIds(userId, distinctIds));

        List<ReviewEligibilityResponse> items = distinctIds.stream()
                .map(productId -> evaluate(productId, purchased, alreadyReviewed))
                .toList();

        return new ReviewEligibilityListResponse(items);
    }

    private static ReviewEligibilityResponse evaluate(
            BigInteger productId, Set<BigInteger> purchased, Set<BigInteger> alreadyReviewed) {

        if (alreadyReviewed.contains(productId)) {
            return new ReviewEligibilityResponse(
                    productId.toString(), false, ReviewEligibilityResponse.ALREADY_REVIEWED);
        }
        if (!purchased.contains(productId)) {
            return new ReviewEligibilityResponse(
                    productId.toString(), false, ReviewEligibilityResponse.NOT_PURCHASED);
        }
        return new ReviewEligibilityResponse(productId.toString(), true, ReviewEligibilityResponse.ELIGIBLE);
    }
}
