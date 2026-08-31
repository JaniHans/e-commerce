package backend.controller;

import backend.dto.product.PageResponse;
import backend.dto.review.ReviewSummaryResponse;
import backend.service.review.ReviewQueryService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigInteger;
import java.util.UUID;

/**
 * Public product review reads.
 * <p>
 * Mapped under {@code /api/products} because that prefix is already {@code permitAll} for
 * GET in {@code SecurityConfig}, so publishing review reads needs no filter chain change.
 * </p>
 */
@RestController
@RequestMapping("/api/products")
public class ProductReviewController {

    private final ReviewQueryService reviewQueryService;

    public ProductReviewController(ReviewQueryService reviewQueryService) {
        this.reviewQueryService = reviewQueryService;
    }

    /**
     * @param jwt optional: anonymous readers get the same list with {@code votedByCurrentUser=false}
     */
    @GetMapping("/{productId}/reviews")
    public ResponseEntity<PageResponse<ReviewSummaryResponse>> listReviews(
            @PathVariable BigInteger productId,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(reviewQueryService.listReviews(productId, sort, page, size, currentUserId(jwt)));
    }

    private static UUID currentUserId(Jwt jwt) {
        return jwt == null ? null : UUID.fromString(jwt.getSubject());
    }
}
