package backend.controller;

import backend.dto.review.CreateReviewRequest;
import backend.dto.review.ReviewEligibilityListResponse;
import backend.dto.review.ReviewHelpfulResponse;
import backend.dto.review.ReviewResponse;
import backend.dto.review.UpdateReviewCommentRequest;
import backend.service.review.ReviewEligibilityService;
import backend.service.review.ReviewHelpfulService;
import backend.service.review.ReviewService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigInteger;
import java.util.List;
import java.util.UUID;

/**
 * Authenticated product review endpoints.
 */
@RestController
@RequestMapping("/api/reviews")
public class ReviewController {

    private final ReviewService reviewService;
    private final ReviewHelpfulService reviewHelpfulService;
    private final ReviewEligibilityService reviewEligibilityService;

    public ReviewController(
            ReviewService reviewService,
            ReviewHelpfulService reviewHelpfulService,
            ReviewEligibilityService reviewEligibilityService) {
        this.reviewService = reviewService;
        this.reviewHelpfulService = reviewHelpfulService;
        this.reviewEligibilityService = reviewEligibilityService;
    }

    @PostMapping
    public ResponseEntity<ReviewResponse> createReview(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateReviewRequest request) {
        ReviewResponse response = reviewService.createReview(currentUserId(jwt), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Writes the comment on a review the caller already owns. The rating is submitted
     * separately, so a shopper can rate from a catalog card and add the text later.
     */
    @PutMapping("/{reviewId}/comment")
    public ResponseEntity<ReviewResponse> updateComment(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable BigInteger reviewId,
            @Valid @RequestBody UpdateReviewCommentRequest request) {
        return ResponseEntity.ok(reviewService.updateComment(currentUserId(jwt), reviewId, request.comment()));
    }

    @PostMapping("/{reviewId}/helpful")
    public ResponseEntity<ReviewHelpfulResponse> voteHelpful(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable BigInteger reviewId) {
        return ResponseEntity.ok(reviewHelpfulService.vote(currentUserId(jwt), reviewId));
    }

    @DeleteMapping("/{reviewId}/helpful")
    public ResponseEntity<ReviewHelpfulResponse> removeHelpfulVote(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable BigInteger reviewId) {
        return ResponseEntity.ok(reviewHelpfulService.removeVote(currentUserId(jwt), reviewId));
    }

    /**
     * The caller's own review of one product, so a product page can show the rating they
     * already gave and prefill the comment form.
     *
     * @return {@code 200} with the review, or {@code 204} when this account has not reviewed it
     */
    @GetMapping("/me")
    public ResponseEntity<ReviewResponse> myReview(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam BigInteger productId) {
        return reviewService.findMyReview(currentUserId(jwt), productId)
                .<ResponseEntity<ReviewResponse>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    /**
     * Batch eligibility so a catalog page resolves every card in one request.
     */
    @GetMapping("/eligibility")
    public ResponseEntity<ReviewEligibilityListResponse> reviewEligibility(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam List<BigInteger> productIds) {
        return ResponseEntity.ok(reviewEligibilityService.resolve(currentUserId(jwt), productIds));
    }

    private static UUID currentUserId(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null || jwt.getSubject().isBlank()) {
            throw new BadCredentialsException("Unauthorized access");
        }
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException malformedSubject) {
            throw new BadCredentialsException("Unauthorized access");
        }
    }
}
