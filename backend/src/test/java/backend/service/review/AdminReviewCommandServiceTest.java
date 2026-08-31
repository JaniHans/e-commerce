package backend.service.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.dto.review.AdminReviewPatchRequest;
import backend.entity.Product;
import backend.entity.Review;
import backend.entity.User;
import backend.enums.ReviewModerationStatus;
import backend.repository.ReviewRepository;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AdminReviewCommandServiceTest {

    @Mock
    private ReviewRepository reviewRepository;
    @Mock
    private ReviewRatingAggregator ratingAggregator;

    private AdminReviewCommandService commandService;

    @BeforeEach
    void setUp() {
        commandService = new AdminReviewCommandService(reviewRepository, ratingAggregator);
    }

    @Test
    void approvingAPendingReviewRebuildsTheProductAggregate() {
        Review review = pendingReview();
        when(reviewRepository.findById(review.getId())).thenReturn(Optional.of(review));
        when(reviewRepository.save(review)).thenReturn(review);

        var response = commandService.patch(review.getId(), new AdminReviewPatchRequest("approved"));

        assertThat(response.moderationStatus()).isEqualTo("approved");
        verify(ratingAggregator).rebuild(review.getProduct());
    }

    @Test
    void rejectingAnApprovedReviewRebuildsTheProductAggregate() {
        Review review = pendingReview();
        review.setModerationStatus(ReviewModerationStatus.APPROVED);
        when(reviewRepository.findById(review.getId())).thenReturn(Optional.of(review));
        when(reviewRepository.save(review)).thenReturn(review);

        commandService.patch(review.getId(), new AdminReviewPatchRequest("rejected"));

        verify(ratingAggregator).rebuild(review.getProduct());
        assertThat(review.getModerationStatus()).isEqualTo(ReviewModerationStatus.REJECTED);
    }

    @Test
    void deletingAnApprovedReviewRebuildsTheProductAggregate() {
        Review review = pendingReview();
        review.setModerationStatus(ReviewModerationStatus.APPROVED);
        when(reviewRepository.findById(review.getId())).thenReturn(Optional.of(review));

        commandService.delete(review.getId());

        verify(reviewRepository).delete(review);
        verify(ratingAggregator).rebuild(review.getProduct());
    }

    @Test
    void deletingAPendingReviewDoesNotRebuildTheAggregate() {
        Review review = pendingReview();
        when(reviewRepository.findById(review.getId())).thenReturn(Optional.of(review));

        commandService.delete(review.getId());

        verify(reviewRepository).delete(review);
        verify(ratingAggregator, never()).rebuild(review.getProduct());
    }

    private static Review pendingReview() {
        Product product = new Product();
        product.setId(BigInteger.valueOf(42));
        product.setRatingAvg(BigDecimal.ZERO);
        product.setRatingCount(0);
        User author = new User();
        author.setId(UUID.randomUUID());
        author.setEmail("buyer@example.test");
        Review review = new Review();
        review.setId(BigInteger.valueOf(7));
        review.setProduct(product);
        review.setUser(author);
        review.setRating(5);
        review.setComment("Nice");
        review.setCreatedAt(Timestamp.from(Instant.parse("2026-08-01T10:00:00Z")));
        review.setModerationStatus(ReviewModerationStatus.PENDING);
        return review;
    }
}
