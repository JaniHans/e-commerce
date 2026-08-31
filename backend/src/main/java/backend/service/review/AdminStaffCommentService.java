package backend.service.review;

import backend.dto.review.StaffCommentRequest;
import backend.dto.review.StaffCommentResponse;
import backend.entity.Product;
import backend.entity.Review;
import backend.entity.ReviewReply;
import backend.entity.User;
import backend.exception.ResourceNotFoundException;
import backend.repository.ProductRepository;
import backend.repository.ReviewReplyRepository;
import backend.repository.ReviewRepository;
import backend.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.time.Instant;
import java.util.UUID;

/**
 * ADMIN store comments on products and replies to customer reviews.
 */
@Slf4j
@Service
public class AdminStaffCommentService {

    static final String STORE_DISPLAY_NAME = "Store";

    private final ReviewReplyRepository reviewReplyRepository;
    private final ReviewRepository reviewRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;

    public AdminStaffCommentService(
            ReviewReplyRepository reviewReplyRepository,
            ReviewRepository reviewRepository,
            ProductRepository productRepository,
            UserRepository userRepository) {
        this.reviewReplyRepository = reviewReplyRepository;
        this.reviewRepository = reviewRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
    }

    /**
     * Posts a product-level store comment. It is not a customer review and does not
     * affect rating aggregates.
     */
    @Transactional
    public StaffCommentResponse commentOnProduct(UUID adminUserId, BigInteger productId, StaffCommentRequest request) {
        User author = requireUser(adminUserId);
        Product product = requireActiveProduct(productId);
        ReviewReply saved = persist(author, product, null, request.body());
        log.info("Staff product comment [commentId={}, productId={}]", saved.getId(), productId);
        return toResponse(saved);
    }

    /**
     * Posts a store reply under one customer review.
     */
    @Transactional
    public StaffCommentResponse replyToReview(UUID adminUserId, BigInteger reviewId, StaffCommentRequest request) {
        User author = requireUser(adminUserId);
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found"));
        ReviewReply saved = persist(author, review.getProduct(), review, request.body());
        log.info("Staff review reply [commentId={}, reviewId={}]", saved.getId(), reviewId);
        return toResponse(saved);
    }

    /**
     * Soft-deletes a store comment or reply.
     */
    @Transactional
    public void deleteComment(BigInteger commentId) {
        ReviewReply comment = reviewReplyRepository.findByIdAndDeletedAtIsNull(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found"));
        comment.setDeletedAt(Instant.now());
        reviewReplyRepository.save(comment);
        log.info("Staff comment deleted [commentId={}]", commentId);
    }

    static StaffCommentResponse toResponse(ReviewReply reply) {
        return new StaffCommentResponse(
                reply.getId().toString(),
                reply.getProduct().getId().toString(),
                reply.getReview() == null ? null : reply.getReview().getId().toString(),
                reply.getBody(),
                STORE_DISPLAY_NAME,
                reply.getCreatedAt());
    }

    private ReviewReply persist(User author, Product product, Review review, String body) {
        ReviewReply reply = new ReviewReply();
        reply.setAuthor(author);
        reply.setProduct(product);
        reply.setReview(review);
        reply.setBody(body.trim());
        reply.setCreatedAt(Instant.now());
        return reviewReplyRepository.save(reply);
    }

    private User requireUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private Product requireActiveProduct(BigInteger productId) {
        return productRepository.findById(productId)
                .filter(found -> found.getDeletedAt() == null)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
    }
}
