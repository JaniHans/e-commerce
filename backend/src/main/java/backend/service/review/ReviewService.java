package backend.service.review;

import backend.dto.review.CreateReviewRequest;
import backend.dto.review.ReviewResponse;
import backend.entity.Product;
import backend.entity.Review;
import backend.entity.User;
import backend.exception.DuplicateException;
import backend.exception.ResourceNotFoundException;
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
import java.util.UUID;

/**
 * Creates product reviews and keeps denormalized rating aggregates in sync.
 */
@Service
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;

    public ReviewService(
            ReviewRepository reviewRepository,
            ProductRepository productRepository,
            UserRepository userRepository) {
        this.reviewRepository = reviewRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
    }

    /**
     * Persists a new 1–5 star review for the authenticated user and updates product aggregates.
     *
     * @param userId  authenticated user id from the JWT subject
     * @param request product id, rating, and optional comment
     * @return created review response
     * @throws ResourceNotFoundException when the user or product does not exist
     * @throws DuplicateException        when the user already reviewed the product
     */
    @Transactional
    public ReviewResponse createReview(UUID userId, CreateReviewRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        BigInteger productId = new BigInteger(request.productId());
        Product product = productRepository.findById(productId)
                .filter(found -> found.getDeletedAt() == null)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));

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
}
