package backend.service.review;

import backend.dto.review.AdminReviewPatchRequest;
import backend.dto.review.AdminReviewResponse;
import backend.entity.Product;
import backend.entity.Review;
import backend.enums.ReviewModerationStatus;
import backend.exception.ResourceNotFoundException;
import backend.repository.ReviewRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;

/**
 * Applies moderation status transitions and keeps rating aggregates in sync.
 */
@Slf4j
@Service
public class AdminReviewCommandService {

    private final ReviewRepository reviewRepository;
    private final ReviewRatingAggregator ratingAggregator;

    public AdminReviewCommandService(
            ReviewRepository reviewRepository,
            ReviewRatingAggregator ratingAggregator) {
        this.reviewRepository = reviewRepository;
        this.ratingAggregator = ratingAggregator;
    }

    /**
     * @param reviewId review being moderated
     * @param request  target status
     */
    @Transactional
    public AdminReviewResponse patch(BigInteger reviewId, AdminReviewPatchRequest request) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found"));
        ReviewModerationStatus previous = review.getModerationStatus() == null
                ? ReviewModerationStatus.APPROVED
                : review.getModerationStatus();
        ReviewModerationStatus next = ReviewModerationStatus.fromQuery(request.moderationStatus());
        review.setModerationStatus(next);
        Review saved = reviewRepository.save(review);
        if (previous != next
                && (previous == ReviewModerationStatus.APPROVED || next == ReviewModerationStatus.APPROVED)) {
            ratingAggregator.rebuild(saved.getProduct());
        }
        log.info("Review moderation [reviewId={}, oldStatus={}, newStatus={}]", reviewId, previous, next);
        return AdminReviewQueryService.toResponse(saved);
    }

    /**
     * Permanently removes a customer review and rebuilds the product rating when the
     * row was contributing to the public aggregate.
     */
    @Transactional
    public void delete(BigInteger reviewId) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found"));
        Product product = review.getProduct();
        ReviewModerationStatus status = review.getModerationStatus() == null
                ? ReviewModerationStatus.APPROVED
                : review.getModerationStatus();
        reviewRepository.delete(review);
        if (status == ReviewModerationStatus.APPROVED) {
            ratingAggregator.rebuild(product);
        }
        log.info("Review deleted [reviewId={}]", reviewId);
    }
}
