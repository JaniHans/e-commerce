package backend.service.review;

import backend.config.ReviewProperties;
import backend.dto.review.ProductReviewPageResponse;
import backend.dto.review.ReviewSummaryResponse;
import backend.dto.review.StaffCommentResponse;
import backend.entity.Review;
import backend.entity.User;
import backend.enums.ReviewModerationStatus;
import backend.enums.ReviewSort;
import backend.exception.ResourceNotFoundException;
import backend.repository.ProductRepository;
import backend.repository.ReviewHelpfulVoteRepository;
import backend.repository.ReviewReplyRepository;
import backend.repository.ReviewRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Read side of the review system.
 * <p>
 * Never recomputes {@code Product.ratingAvg}: the aggregate is written when a review is
 * created or deleted and is only read here. Public lists include {@code approved} rows only.
 * </p>
 */
@Service
public class ReviewQueryService {

    /**
     * Shown when the account still exists but carries no public name. This is the common case:
     * email registration never populates {@code app_user.username}, and the profile first and last
     * name are encrypted PII that must not appear on an unauthenticated read path.
     * The purchase check guarantees the author bought the product, so this label is accurate.
     */
    private static final String ANONYMOUS_AUTHOR = "Verified buyer";

    /** Shown when the author's account has been soft-deleted. */
    private static final String DELETED_AUTHOR = "Former customer";

    private final ReviewRepository reviewRepository;
    private final ReviewHelpfulVoteRepository helpfulVoteRepository;
    private final ReviewReplyRepository reviewReplyRepository;
    private final ProductRepository productRepository;
    private final ReviewProperties reviewProperties;

    public ReviewQueryService(
            ReviewRepository reviewRepository,
            ReviewHelpfulVoteRepository helpfulVoteRepository,
            ReviewReplyRepository reviewReplyRepository,
            ProductRepository productRepository,
            ReviewProperties reviewProperties) {
        this.reviewRepository = reviewRepository;
        this.helpfulVoteRepository = helpfulVoteRepository;
        this.reviewReplyRepository = reviewReplyRepository;
        this.productRepository = productRepository;
        this.reviewProperties = reviewProperties;
    }

    /**
     * Lists reviews for one product.
     *
     * @param productId     product being read
     * @param rawSort       {@code helpful}, {@code newest}, or {@code rating}; defaults to helpful
     * @param page          zero-based page index; negatives are clamped to the first page
     * @param size          page size; clamped into the configured range
     * @param currentUserId caller, or {@code null} for anonymous readers
     * @return one page of reviews, newest-first within equal sort keys, plus product-level store comments
     * @throws ResourceNotFoundException when the product does not exist or is soft-deleted
     */
    @Transactional(readOnly = true)
    public ProductReviewPageResponse listReviews(
            BigInteger productId, String rawSort, Integer page, Integer size, UUID currentUserId) {

        boolean productExists = productRepository.findById(productId)
                .filter(found -> found.getDeletedAt() == null)
                .isPresent();
        if (!productExists) {
            throw new ResourceNotFoundException("Product not found");
        }

        ReviewSort sort = ReviewSort.fromQuery(rawSort);
        int safePage = page == null ? 0 : Math.max(page, 0);
        int safeSize = reviewProperties.resolvePageSize(size);

        Page<Review> reviews = reviewRepository.findByProduct_IdAndModerationStatus(
                productId, ReviewModerationStatus.APPROVED, PageRequest.of(safePage, safeSize, sort.toSort()));

        Set<BigInteger> votedReviewIds = votedReviewIds(reviews.getContent(), currentUserId);
        Map<BigInteger, List<StaffCommentResponse>> repliesByReviewId = repliesByReviewId(reviews.getContent());

        List<ReviewSummaryResponse> content = reviews.getContent().stream()
                .map(review -> toSummary(
                        review,
                        votedReviewIds.contains(review.getId()),
                        repliesByReviewId.getOrDefault(review.getId(), List.of())))
                .toList();

        return new ProductReviewPageResponse(
                content,
                reviews.getNumber(),
                reviews.getSize(),
                reviews.getTotalElements(),
                reviews.getTotalPages(),
                productStaffComments(productId));
    }

    private Map<BigInteger, List<StaffCommentResponse>> repliesByReviewId(List<Review> reviews) {
        if (reviews.isEmpty()) {
            return Map.of();
        }
        List<BigInteger> reviewIds = reviews.stream().map(Review::getId).toList();
        return reviewReplyRepository.findByReview_IdInAndDeletedAtIsNullOrderByCreatedAtAsc(reviewIds).stream()
                .collect(Collectors.groupingBy(
                        reply -> reply.getReview().getId(),
                        Collectors.mapping(AdminStaffCommentService::toResponse, Collectors.toList())));
    }

    private List<StaffCommentResponse> productStaffComments(BigInteger productId) {
        return reviewReplyRepository
                .findByProduct_IdAndReviewIsNullAndDeletedAtIsNullOrderByCreatedAtAsc(productId)
                .stream()
                .map(AdminStaffCommentService::toResponse)
                .toList();
    }

    private Set<BigInteger> votedReviewIds(List<Review> reviews, UUID currentUserId) {
        if (currentUserId == null || reviews.isEmpty()) {
            return Set.of();
        }
        List<BigInteger> reviewIds = reviews.stream().map(Review::getId).toList();
        return new HashSet<>(helpfulVoteRepository.findVotedReviewIds(currentUserId, reviewIds));
    }

    private static ReviewSummaryResponse toSummary(
            Review review, boolean votedByCurrentUser, List<StaffCommentResponse> staffReplies) {
        return new ReviewSummaryResponse(
                review.getId().toString(),
                review.getProduct().getId().toString(),
                review.getRating(),
                review.getComment() == null ? "" : review.getComment(),
                toInstant(review.getCreatedAt()),
                authorDisplayName(review.getUser()),
                review.getHelpfulCount(),
                votedByCurrentUser,
                staffReplies);
    }

    private static Instant toInstant(Timestamp createdAt) {
        return createdAt == null ? null : createdAt.toInstant();
    }

    private static String authorDisplayName(User author) {
        if (author == null || author.getDeletedAt() != null) {
            return DELETED_AUTHOR;
        }
        String username = author.getUsername();
        return username == null || username.isBlank() ? ANONYMOUS_AUTHOR : username;
    }
}
