package backend.service.review;

import backend.dto.review.CreateReviewRequest;
import backend.dto.review.ReviewResponse;
import backend.entity.Product;
import backend.entity.Review;
import backend.entity.User;
import backend.enums.ReviewModerationStatus;
import backend.exception.DuplicateException;
import backend.exception.ResourceNotFoundException;
import backend.exception.ReviewNotPurchasedException;
import backend.repository.ProductRepository;
import backend.repository.ReviewRepository;
import backend.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Creates product reviews and keeps denormalized rating aggregates in sync.
 */
@Service
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final ReviewPurchaseVerifier purchaseVerifier;
    private final ReviewRatingAggregator ratingAggregator;

    public ReviewService(
            ReviewRepository reviewRepository,
            ProductRepository productRepository,
            UserRepository userRepository,
            ReviewPurchaseVerifier purchaseVerifier,
            ReviewRatingAggregator ratingAggregator) {
        this.reviewRepository = reviewRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.purchaseVerifier = purchaseVerifier;
        this.ratingAggregator = ratingAggregator;
    }

    /**
     * Persists a new 1–5 star review as {@code approved}, then rebuilds product aggregates.
     *
     * @param userId  authenticated user id from the JWT subject
     * @param request product id, rating, and optional comment
     * @return created review response
     * @throws ResourceNotFoundException    when the user or product does not exist
     * @throws ReviewNotPurchasedException  when the user never bought the product
     * @throws DuplicateException           when the user already reviewed the product
     */
    @Transactional
    public ReviewResponse createReview(UUID userId, CreateReviewRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        BigInteger productId = new BigInteger(request.productId());
        Product product = productRepository.findById(productId)
                .filter(found -> found.getDeletedAt() == null)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));

        if (!purchaseVerifier.hasPurchased(userId, productId)) {
            throw new ReviewNotPurchasedException();
        }

        if (reviewRepository.existsByUser_IdAndProduct_Id(userId, productId)) {
            throw new DuplicateException("You have already reviewed this product");
        }

        Instant now = Instant.now();
        String comment = request.comment() == null ? "" : request.comment().trim();

        Review review = new Review();
        review.setUser(user);
        review.setProduct(product);
        review.setRating(request.rating());
        review.setComment(comment);
        review.setCreatedAt(Timestamp.from(now));
        review.setModerationStatus(ReviewModerationStatus.APPROVED);

        Review saved = reviewRepository.save(review);
        ratingAggregator.rebuild(product);

        return new ReviewResponse(
                saved.getId().toString(),
                product.getId().toString(),
                saved.getRating(),
                saved.getComment() == null ? "" : saved.getComment(),
                now
        );
    }

    /**
     * Replaces the comment on a review the caller already owns, leaving the rating untouched.
     * <p>
     * A review belonging to someone else is reported as missing rather than forbidden, so the
     * endpoint cannot be used to probe which review ids exist.
     * </p>
     *
     * @param userId   authenticated user id from the JWT subject
     * @param reviewId review being edited
     * @param comment  new text, or {@code null}/blank to clear it
     * @return the review after the update
     * @throws ResourceNotFoundException when the review does not exist or belongs to another account
     */
    @Transactional
    public ReviewResponse updateComment(UUID userId, BigInteger reviewId, String comment) {
        Review review = reviewRepository.findById(reviewId)
                .filter(found -> found.getUser() != null && found.getUser().getId().equals(userId))
                .orElseThrow(() -> new ResourceNotFoundException("Review not found"));

        review.setComment(comment == null ? "" : comment.trim());
        Review saved = reviewRepository.save(review);

        return toResponse(saved);
    }

    /**
     * Reads the caller's own review of one product.
     *
     * @param userId    authenticated user id from the JWT subject
     * @param productId product being looked up
     * @return the review, or empty when this account has not reviewed the product
     */
    @Transactional(readOnly = true)
    public Optional<ReviewResponse> findMyReview(UUID userId, BigInteger productId) {
        return reviewRepository.findByUser_IdAndProduct_Id(userId, productId)
                .map(ReviewService::toResponse);
    }

    private static ReviewResponse toResponse(Review review) {
        return new ReviewResponse(
                review.getId().toString(),
                review.getProduct().getId().toString(),
                review.getRating(),
                review.getComment() == null ? "" : review.getComment(),
                review.getCreatedAt() == null ? null : review.getCreatedAt().toInstant()
        );
    }
}
