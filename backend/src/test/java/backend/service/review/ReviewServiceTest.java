package backend.service.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

    private static final UUID REVIEWER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final BigInteger PRODUCT_ID = BigInteger.valueOf(42);
    private static final BigInteger REVIEW_ID = BigInteger.valueOf(7);

    @Mock
    private ReviewRepository reviewRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ReviewPurchaseVerifier purchaseVerifier;
    @Mock
    private ReviewRatingAggregator ratingAggregator;

    private ReviewService reviewService;

    @BeforeEach
    void setUp() {
        reviewService = new ReviewService(
                reviewRepository, productRepository, userRepository, purchaseVerifier, ratingAggregator);
    }

    @Test
    void buyerCanReviewAndAggregateIsRecalculated() {
        User reviewer = reviewer();
        Product product = product(new BigDecimal("4.0"), 3);
        when(userRepository.findById(REVIEWER_ID)).thenReturn(Optional.of(reviewer));
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));
        when(purchaseVerifier.hasPurchased(REVIEWER_ID, PRODUCT_ID)).thenReturn(true);
        when(reviewRepository.existsByUser_IdAndProduct_Id(REVIEWER_ID, PRODUCT_ID)).thenReturn(false);
        when(reviewRepository.save(any(Review.class))).thenAnswer(invocation -> {
            Review saved = invocation.getArgument(0);
            saved.setId(BigInteger.ONE);
            return saved;
        });

        ReviewResponse response = reviewService.createReview(
                REVIEWER_ID, new CreateReviewRequest(PRODUCT_ID.toString(), 5, "Solid build"));

        assertThat(response.productId()).isEqualTo(PRODUCT_ID.toString());
        assertThat(response.rating()).isEqualTo(5);
        assertThat(response.comment()).isEqualTo("Solid build");

        ArgumentCaptor<Review> savedReview = ArgumentCaptor.forClass(Review.class);
        verify(reviewRepository).save(savedReview.capture());
        assertThat(savedReview.getValue().getModerationStatus())
                .isEqualTo(backend.enums.ReviewModerationStatus.APPROVED);
        verify(ratingAggregator).rebuild(product);
        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    void nonBuyerIsRejectedBeforeAnythingIsWritten() {
        when(userRepository.findById(REVIEWER_ID)).thenReturn(Optional.of(reviewer()));
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product(BigDecimal.ZERO, 0)));
        when(purchaseVerifier.hasPurchased(REVIEWER_ID, PRODUCT_ID)).thenReturn(false);

        assertThatThrownBy(() -> reviewService.createReview(
                REVIEWER_ID, new CreateReviewRequest(PRODUCT_ID.toString(), 4, "Never bought it")))
                .isInstanceOf(ReviewNotPurchasedException.class);

        verify(reviewRepository, never()).save(any(Review.class));
        verify(productRepository, never()).save(any(Product.class));
        verify(ratingAggregator, never()).rebuild(any(Product.class));
    }

    @Test
    void secondReviewFromTheSameBuyerIsRejected() {
        when(userRepository.findById(REVIEWER_ID)).thenReturn(Optional.of(reviewer()));
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product(BigDecimal.ZERO, 0)));
        when(purchaseVerifier.hasPurchased(REVIEWER_ID, PRODUCT_ID)).thenReturn(true);
        when(reviewRepository.existsByUser_IdAndProduct_Id(REVIEWER_ID, PRODUCT_ID)).thenReturn(true);

        assertThatThrownBy(() -> reviewService.createReview(
                REVIEWER_ID, new CreateReviewRequest(PRODUCT_ID.toString(), 4, "Again")))
                .isInstanceOf(DuplicateException.class);

        verify(reviewRepository, never()).save(any(Review.class));
    }

    @Test
    void softDeletedProductCannotBeReviewed() {
        Product deleted = product(BigDecimal.ZERO, 0);
        deleted.setDeletedAt(Instant.parse("2026-08-01T00:00:00Z"));
        when(userRepository.findById(REVIEWER_ID)).thenReturn(Optional.of(reviewer()));
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(deleted));

        assertThatThrownBy(() -> reviewService.createReview(
                REVIEWER_ID, new CreateReviewRequest(PRODUCT_ID.toString(), 4, "Gone")))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(purchaseVerifier, never()).hasPurchased(any(), any());
    }

    @Test
    void nullCommentIsStoredAsEmptyString() {
        when(userRepository.findById(REVIEWER_ID)).thenReturn(Optional.of(reviewer()));
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product(BigDecimal.ZERO, 0)));
        when(purchaseVerifier.hasPurchased(REVIEWER_ID, PRODUCT_ID)).thenReturn(true);
        when(reviewRepository.existsByUser_IdAndProduct_Id(REVIEWER_ID, PRODUCT_ID)).thenReturn(false);
        when(reviewRepository.save(any(Review.class))).thenAnswer(invocation -> {
            Review saved = invocation.getArgument(0);
            saved.setId(BigInteger.ONE);
            return saved;
        });

        ReviewResponse response = reviewService.createReview(
                REVIEWER_ID, new CreateReviewRequest(PRODUCT_ID.toString(), 3, null));

        assertThat(response.comment()).isEmpty();
    }

    @Test
    void ownerCanReplaceTheCommentWithoutTouchingTheRating() {
        Review review = existingReview(reviewer());
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(review));
        when(reviewRepository.save(any(Review.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ReviewResponse response = reviewService.updateComment(REVIEWER_ID, REVIEW_ID, "  Held up well  ");

        assertThat(response.id()).isEqualTo(REVIEW_ID.toString());
        assertThat(response.comment()).isEqualTo("Held up well");
        assertThat(response.rating()).isEqualTo(4);
        verify(productRepository, never()).save(any(Product.class));
        verify(ratingAggregator, never()).rebuild(any(Product.class));
    }

    @Test
    void blankCommentClearsTheStoredText() {
        Review review = existingReview(reviewer());
        review.setComment("Old text");
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(review));
        when(reviewRepository.save(any(Review.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(reviewService.updateComment(REVIEWER_ID, REVIEW_ID, "   ").comment()).isEmpty();
    }

    @Test
    void aReviewOwnedByAnotherAccountIsReportedAsMissing() {
        User someoneElse = new User();
        someoneElse.setId(UUID.fromString("22222222-2222-2222-2222-222222222222"));
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(existingReview(someoneElse)));

        assertThatThrownBy(() -> reviewService.updateComment(REVIEWER_ID, REVIEW_ID, "Not mine"))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(reviewRepository, never()).save(any(Review.class));
    }

    @Test
    void commentOnAMissingReviewIsRejected() {
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reviewService.updateComment(REVIEWER_ID, REVIEW_ID, "Gone"))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(reviewRepository, never()).save(any(Review.class));
    }

    @Test
    void myReviewIsReturnedWhenTheAccountHasOne() {
        when(reviewRepository.findByUser_IdAndProduct_Id(REVIEWER_ID, PRODUCT_ID))
                .thenReturn(Optional.of(existingReview(reviewer())));

        assertThat(reviewService.findMyReview(REVIEWER_ID, PRODUCT_ID))
                .hasValueSatisfying(response -> {
                    assertThat(response.productId()).isEqualTo(PRODUCT_ID.toString());
                    assertThat(response.rating()).isEqualTo(4);
                });
    }

    @Test
    void myReviewIsEmptyWhenTheAccountHasNotReviewedTheProduct() {
        when(reviewRepository.findByUser_IdAndProduct_Id(REVIEWER_ID, PRODUCT_ID))
                .thenReturn(Optional.empty());

        assertThat(reviewService.findMyReview(REVIEWER_ID, PRODUCT_ID)).isEmpty();
    }

    private static User reviewer() {
        User user = new User();
        user.setId(REVIEWER_ID);
        user.setUsername("buyer");
        return user;
    }

    private static Review existingReview(User owner) {
        Review review = new Review();
        review.setId(REVIEW_ID);
        review.setUser(owner);
        review.setProduct(product(new BigDecimal("4.0"), 2));
        review.setRating(4);
        review.setComment("");
        review.setCreatedAt(Timestamp.from(Instant.parse("2026-08-01T10:00:00Z")));
        return review;
    }

    private static Product product(BigDecimal ratingAvg, int ratingCount) {
        Product product = new Product();
        product.setId(PRODUCT_ID);
        product.setRatingAvg(ratingAvg);
        product.setRatingCount(ratingCount);
        return product;
    }
}
