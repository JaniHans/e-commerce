package backend.service.review;

import backend.dto.review.AdminReviewListResponse;
import backend.dto.review.AdminReviewResponse;
import backend.entity.Review;
import backend.entity.User;
import backend.enums.ReviewModerationStatus;
import backend.repository.ReviewRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Admin list of reviews across all moderation states.
 */
@Service
public class AdminReviewQueryService {

    private static final int MAX_PAGE_SIZE = 50;

    private final ReviewRepository reviewRepository;

    public AdminReviewQueryService(ReviewRepository reviewRepository) {
        this.reviewRepository = reviewRepository;
    }

    /**
     * @param status optional {@code pending}, {@code approved}, or {@code rejected}
     */
    @Transactional(readOnly = true)
    public AdminReviewListResponse list(String status, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Specification<Review> spec = hasStatus(status);
        Page<Review> result = reviewRepository.findAll(
                spec, PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt")));
        List<AdminReviewResponse> items = result.getContent().stream()
                .map(AdminReviewQueryService::toResponse)
                .toList();
        return new AdminReviewListResponse(
                items, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    private static Specification<Review> hasStatus(String status) {
        if (status == null || status.isBlank()) {
            return Specification.unrestricted();
        }
        ReviewModerationStatus parsed = ReviewModerationStatus.fromQuery(status);
        return (root, query, cb) -> cb.equal(root.get("moderationStatus"), parsed);
    }

    static AdminReviewResponse toResponse(Review review) {
        User author = review.getUser();
        return new AdminReviewResponse(
                review.getId().toString(),
                review.getProduct() == null ? null : review.getProduct().getId().toString(),
                review.getRating(),
                review.getComment() == null ? "" : review.getComment(),
                review.getCreatedAt() == null ? null : review.getCreatedAt().toInstant(),
                review.getModerationStatus() == null
                        ? ReviewModerationStatus.APPROVED.toWire()
                        : review.getModerationStatus().toWire(),
                author == null ? null : author.getId().toString(),
                author == null ? null : author.getEmail());
    }
}
