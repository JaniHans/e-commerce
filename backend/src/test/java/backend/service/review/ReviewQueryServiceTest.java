package backend.service.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.config.ReviewProperties;
import backend.dto.review.ProductReviewPageResponse;
import backend.dto.review.ReviewSummaryResponse;
import backend.entity.Product;
import backend.entity.Review;
import backend.entity.ReviewReply;
import backend.entity.User;
import backend.enums.ReviewModerationStatus;
import backend.exception.ResourceNotFoundException;
import backend.repository.ProductRepository;
import backend.repository.ReviewHelpfulVoteRepository;
import backend.repository.ReviewReplyRepository;
import backend.repository.ReviewRepository;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class ReviewQueryServiceTest {

    private static final BigInteger PRODUCT_ID = BigInteger.valueOf(42);
    private static final UUID READER_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");

    @Mock
    private ReviewRepository reviewRepository;
    @Mock
    private ReviewHelpfulVoteRepository helpfulVoteRepository;
    @Mock
    private ReviewReplyRepository reviewReplyRepository;
    @Mock
    private ProductRepository productRepository;

    private ReviewQueryService reviewQueryService;

    @BeforeEach
    void setUp() {
        ReviewProperties properties = new ReviewProperties();
        properties.setDefaultPageSize(10);
        properties.setMaxPageSize(50);
        properties.setMaxEligibilityBatchSize(50);
        reviewQueryService = new ReviewQueryService(
                reviewRepository, helpfulVoteRepository, reviewReplyRepository, productRepository, properties);
        lenient().when(reviewReplyRepository.findByProduct_IdAndReviewIsNullAndDeletedAtIsNullOrderByCreatedAtAsc(any()))
                .thenReturn(List.of());
        lenient().when(reviewReplyRepository.findByReview_IdInAndDeletedAtIsNullOrderByCreatedAtAsc(any()))
                .thenReturn(List.of());
    }

    @Test
    void defaultsToHelpfulnessOrderAndConfiguredPageSize() {
        productExists();
        when(reviewRepository.findByProduct_IdAndModerationStatus(eq(PRODUCT_ID), eq(ReviewModerationStatus.APPROVED), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        reviewQueryService.listReviews(PRODUCT_ID, null, null, null, null);

        Pageable pageable = capturePageable();
        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(10);
        assertThat(pageable.getSort()).isEqualTo(
                Sort.by(Sort.Order.desc("helpfulCount"), Sort.Order.desc("id")));
    }

    @Test
    void newestSortOrdersByCreationDate() {
        productExists();
        when(reviewRepository.findByProduct_IdAndModerationStatus(eq(PRODUCT_ID), eq(ReviewModerationStatus.APPROVED), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        reviewQueryService.listReviews(PRODUCT_ID, "newest", 0, 5, null);

        assertThat(capturePageable().getSort()).isEqualTo(
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
    }

    @Test
    void pageSizeIsClampedToTheConfiguredMaximum() {
        productExists();
        when(reviewRepository.findByProduct_IdAndModerationStatus(eq(PRODUCT_ID), eq(ReviewModerationStatus.APPROVED), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        reviewQueryService.listReviews(PRODUCT_ID, "helpful", -3, 5000, null);

        Pageable pageable = capturePageable();
        assertThat(pageable.getPageSize()).isEqualTo(50);
        assertThat(pageable.getPageNumber()).isZero();
    }

    @Test
    void unsupportedSortIsRejected() {
        productExists();

        assertThatThrownBy(() -> reviewQueryService.listReviews(PRODUCT_ID, "cheapest", 0, 10, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void missingProductIsNotFound() {
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reviewQueryService.listReviews(PRODUCT_ID, null, 0, 10, null))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(reviewRepository, never()).findByProduct_IdAndModerationStatus(any(), any(), any());
    }

    @Test
    void anonymousReaderSkipsTheVoteLookupAndSeesNoVotes() {
        productExists();
        when(reviewRepository.findByProduct_IdAndModerationStatus(eq(PRODUCT_ID), eq(ReviewModerationStatus.APPROVED), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(review(BigInteger.ONE, 2))));

        ProductReviewPageResponse page =
                reviewQueryService.listReviews(PRODUCT_ID, null, 0, 10, null);

        verify(helpfulVoteRepository, never()).findVotedReviewIds(any(), any());
        assertThat(page.content()).singleElement()
                .satisfies(summary -> {
                    assertThat(summary.votedByCurrentUser()).isFalse();
                    assertThat(summary.helpfulCount()).isEqualTo(2);
                    assertThat(summary.authorDisplayName()).isEqualTo("buyer");
                });
    }

    @Test
    void signedInReaderSeesOwnVotesMarked() {
        productExists();
        when(reviewRepository.findByProduct_IdAndModerationStatus(eq(PRODUCT_ID), eq(ReviewModerationStatus.APPROVED), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(review(BigInteger.ONE, 2), review(BigInteger.TWO, 9))));
        when(helpfulVoteRepository.findVotedReviewIds(eq(READER_ID), any()))
                .thenReturn(List.of(BigInteger.TWO));

        ProductReviewPageResponse page =
                reviewQueryService.listReviews(PRODUCT_ID, null, 0, 10, READER_ID);

        assertThat(page.content())
                .extracting(ReviewSummaryResponse::id, ReviewSummaryResponse::votedByCurrentUser)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("1", false),
                        org.assertj.core.groups.Tuple.tuple("2", true));
    }

    @Test
    void authorWithoutAUsernameIsLabelledAVerifiedBuyerNotAFormerCustomer() {
        productExists();
        Review review = review(BigInteger.ONE, 0);
        // Email registration never populates app_user.username, so this is the common case.
        review.getUser().setUsername(null);
        when(reviewRepository.findByProduct_IdAndModerationStatus(eq(PRODUCT_ID), eq(ReviewModerationStatus.APPROVED), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(review)));

        ProductReviewPageResponse page =
                reviewQueryService.listReviews(PRODUCT_ID, null, 0, 10, null);

        assertThat(page.content()).singleElement()
                .extracting(ReviewSummaryResponse::authorDisplayName)
                .isEqualTo("Verified buyer");
    }

    @Test
    void softDeletedAuthorIsLabelledAFormerCustomer() {
        productExists();
        Review review = review(BigInteger.ONE, 0);
        review.getUser().setDeletedAt(Instant.parse("2026-08-10T00:00:00Z"));
        when(reviewRepository.findByProduct_IdAndModerationStatus(eq(PRODUCT_ID), eq(ReviewModerationStatus.APPROVED), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(review)));

        ProductReviewPageResponse page =
                reviewQueryService.listReviews(PRODUCT_ID, null, 0, 10, null);

        assertThat(page.content()).singleElement()
                .extracting(ReviewSummaryResponse::authorDisplayName)
                .isEqualTo("Former customer");
    }

    @Test
    void listNeverExposesTheAuthorEmail() {
        productExists();
        Review review = review(BigInteger.ONE, 0);
        review.getUser().setEmail("buyer@example.test");
        when(reviewRepository.findByProduct_IdAndModerationStatus(eq(PRODUCT_ID), eq(ReviewModerationStatus.APPROVED), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(review)));

        ProductReviewPageResponse page =
                reviewQueryService.listReviews(PRODUCT_ID, null, 0, 10, null);

        assertThat(page.content()).singleElement()
                .extracting(ReviewSummaryResponse::authorDisplayName)
                .asString()
                .doesNotContain("@");
    }

    @Test
    void approvedReviewIncludesStoreRepliesAndProductLevelComments() {
        productExists();
        Review customerReview = review(BigInteger.ONE, 0);
        when(reviewRepository.findByProduct_IdAndModerationStatus(
                eq(PRODUCT_ID), eq(ReviewModerationStatus.APPROVED), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(customerReview)));

        ReviewReply reply = new ReviewReply();
        reply.setId(BigInteger.TEN);
        reply.setProduct(customerReview.getProduct());
        reply.setReview(customerReview);
        reply.setBody("Glad it arrived");
        reply.setCreatedAt(Instant.parse("2026-08-31T12:00:00Z"));
        when(reviewReplyRepository.findByReview_IdInAndDeletedAtIsNullOrderByCreatedAtAsc(any()))
                .thenReturn(List.of(reply));

        ReviewReply productComment = new ReviewReply();
        productComment.setId(BigInteger.valueOf(11));
        productComment.setProduct(customerReview.getProduct());
        productComment.setBody("Restocked today");
        productComment.setCreatedAt(Instant.parse("2026-08-31T09:00:00Z"));
        when(reviewReplyRepository.findByProduct_IdAndReviewIsNullAndDeletedAtIsNullOrderByCreatedAtAsc(PRODUCT_ID))
                .thenReturn(List.of(productComment));

        ProductReviewPageResponse page = reviewQueryService.listReviews(PRODUCT_ID, null, 0, 10, null);

        assertThat(page.content().getFirst().staffReplies())
                .singleElement()
                .extracting(backend.dto.review.StaffCommentResponse::body)
                .isEqualTo("Glad it arrived");
        assertThat(page.staffComments())
                .singleElement()
                .extracting(backend.dto.review.StaffCommentResponse::body)
                .isEqualTo("Restocked today");
    }

    private void productExists() {
        Product product = new Product();
        product.setId(PRODUCT_ID);
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));
    }

    private Pageable capturePageable() {
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(reviewRepository).findByProduct_IdAndModerationStatus(
                eq(PRODUCT_ID), eq(ReviewModerationStatus.APPROVED), captor.capture());
        return captor.getValue();
    }

    private static Review review(BigInteger id, int helpfulCount) {
        Product product = new Product();
        product.setId(PRODUCT_ID);

        User author = new User();
        author.setUsername("buyer");

        Review review = new Review();
        review.setId(id);
        review.setProduct(product);
        review.setUser(author);
        review.setRating(5);
        review.setComment("Good");
        review.setHelpfulCount(helpfulCount);
        review.setCreatedAt(Timestamp.from(Instant.parse("2026-08-01T10:00:00Z")));
        return review;
    }
}
