package backend.service.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.dto.review.StaffCommentRequest;
import backend.entity.Product;
import backend.entity.Review;
import backend.entity.ReviewReply;
import backend.entity.User;
import backend.exception.ResourceNotFoundException;
import backend.repository.ProductRepository;
import backend.repository.ReviewReplyRepository;
import backend.repository.ReviewRepository;
import backend.repository.UserRepository;
import java.math.BigInteger;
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
class AdminStaffCommentServiceTest {

    private static final UUID ADMIN_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final BigInteger PRODUCT_ID = BigInteger.valueOf(42);
    private static final BigInteger REVIEW_ID = BigInteger.valueOf(7);

    @Mock
    private ReviewReplyRepository reviewReplyRepository;
    @Mock
    private ReviewRepository reviewRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private UserRepository userRepository;

    private AdminStaffCommentService service;

    @BeforeEach
    void setUp() {
        service = new AdminStaffCommentService(
                reviewReplyRepository, reviewRepository, productRepository, userRepository);
    }

    @Test
    void commentOnProductPersistsAProductLevelRow() {
        User admin = admin();
        Product product = product();
        when(userRepository.findById(ADMIN_ID)).thenReturn(Optional.of(admin));
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));
        when(reviewReplyRepository.save(any(ReviewReply.class))).thenAnswer(invocation -> {
            ReviewReply saved = invocation.getArgument(0);
            saved.setId(BigInteger.TEN);
            return saved;
        });

        var response = service.commentOnProduct(ADMIN_ID, PRODUCT_ID, new StaffCommentRequest("  Restocked  "));

        ArgumentCaptor<ReviewReply> captor = ArgumentCaptor.forClass(ReviewReply.class);
        verify(reviewReplyRepository).save(captor.capture());
        assertThat(captor.getValue().getReview()).isNull();
        assertThat(captor.getValue().getBody()).isEqualTo("Restocked");
        assertThat(response.authorDisplayName()).isEqualTo("Store");
        assertThat(response.reviewId()).isNull();
    }

    @Test
    void replyToReviewAttachesTheCustomerReview() {
        User admin = admin();
        Review review = new Review();
        review.setId(REVIEW_ID);
        review.setProduct(product());
        when(userRepository.findById(ADMIN_ID)).thenReturn(Optional.of(admin));
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(review));
        when(reviewReplyRepository.save(any(ReviewReply.class))).thenAnswer(invocation -> {
            ReviewReply saved = invocation.getArgument(0);
            saved.setId(BigInteger.TWO);
            return saved;
        });

        var response = service.replyToReview(ADMIN_ID, REVIEW_ID, new StaffCommentRequest("Thanks"));

        ArgumentCaptor<ReviewReply> captor = ArgumentCaptor.forClass(ReviewReply.class);
        verify(reviewReplyRepository).save(captor.capture());
        assertThat(captor.getValue().getReview()).isEqualTo(review);
        assertThat(response.reviewId()).isEqualTo("7");
    }

    @Test
    void deleteCommentSoftDeletes() {
        ReviewReply reply = new ReviewReply();
        reply.setId(BigInteger.TEN);
        when(reviewReplyRepository.findByIdAndDeletedAtIsNull(BigInteger.TEN)).thenReturn(Optional.of(reply));
        when(reviewReplyRepository.save(reply)).thenReturn(reply);

        service.deleteComment(BigInteger.TEN);

        assertThat(reply.getDeletedAt()).isNotNull();
        verify(reviewReplyRepository).save(reply);
    }

    @Test
    void missingProductIsNotFound() {
        when(userRepository.findById(ADMIN_ID)).thenReturn(Optional.of(admin()));
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                service.commentOnProduct(ADMIN_ID, PRODUCT_ID, new StaffCommentRequest("Hi")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private static User admin() {
        User user = new User();
        user.setId(ADMIN_ID);
        user.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        return user;
    }

    private static Product product() {
        Product product = new Product();
        product.setId(PRODUCT_ID);
        return product;
    }
}
