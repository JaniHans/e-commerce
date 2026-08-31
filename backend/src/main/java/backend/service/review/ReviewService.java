package backend.service.review;

import backend.dto.review.CreateReviewRequest;
import backend.dto.review.ReviewResponse;
import backend.entity.Product;
import backend.entity.Review;
import backend.entity.User;
import backend.exception.DuplicateException;
import backend.exception.ResourceNotFoundException;
import backend.exception.ReviewNotPurchasedException;
import backend.repository.ProductRepository;
import backend.repository.ReviewRepository;
import backend.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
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

    public ReviewService(
            ReviewRepository reviewRepository,
            ProductRepository productRepository,
            UserRepository userRepository,
            ReviewPurchaseVerifier purchaseVerifier) {
        this.reviewRepository = reviewRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.purchaseVerifier = purchaseVerifier;
    }

    /**
     * Persists a new 1–5 star review for the authenticated user and updates product aggregates.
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

        Review saved = reviewRepository.save(review);
        updateProductRatingAggregate(product, request.rating());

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

    private void updateProductRatingAggregate(Product product, int newRating) {
        int previousCount = product.getRatingCount();
        BigDecimal previousAvg = product.getRatingAvg() == null ? BigDecimal.ZERO : product.getRatingAvg();

        BigDecimal newAvg = previousAvg
                .multiply(BigDecimal.valueOf(previousCount))
                .add(BigDecimal.valueOf(newRating))
                .divide(BigDecimal.valueOf(previousCount + 1L), 1, RoundingMode.HALF_UP);

        product.setRatingAvg(newAvg);
        product.setRatingCount(previousCount + 1);
        productRepository.save(product);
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
