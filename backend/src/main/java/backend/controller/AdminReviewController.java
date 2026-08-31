package backend.controller;

import backend.dto.review.AdminReviewListResponse;
import backend.dto.review.AdminReviewPatchRequest;
import backend.dto.review.AdminReviewResponse;
import backend.dto.review.StaffCommentRequest;
import backend.dto.review.StaffCommentResponse;
import backend.service.review.AdminReviewCommandService;
import backend.service.review.AdminReviewQueryService;
import backend.service.review.AdminStaffCommentService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigInteger;
import java.net.URI;
import java.util.UUID;

/**
 * ADMIN-only review moderation, store replies, and review deletion. Paths sit under {@code /api/admin/**}.
 */
@RestController
@RequestMapping("/api/admin/reviews")
@PreAuthorize("hasAuthority('ADMIN')")
public class AdminReviewController {

    private final AdminReviewQueryService adminReviewQueryService;
    private final AdminReviewCommandService adminReviewCommandService;
    private final AdminStaffCommentService adminStaffCommentService;

    public AdminReviewController(
            AdminReviewQueryService adminReviewQueryService,
            AdminReviewCommandService adminReviewCommandService,
            AdminStaffCommentService adminStaffCommentService) {
        this.adminReviewQueryService = adminReviewQueryService;
        this.adminReviewCommandService = adminReviewCommandService;
        this.adminStaffCommentService = adminStaffCommentService;
    }

    @GetMapping
    public ResponseEntity<AdminReviewListResponse> listReviews(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(adminReviewQueryService.list(status, page, size));
    }

    @PatchMapping("/{reviewId}")
    public ResponseEntity<AdminReviewResponse> patchReview(
            @PathVariable BigInteger reviewId,
            @Valid @RequestBody AdminReviewPatchRequest request) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(adminReviewCommandService.patch(reviewId, request));
    }

    @PostMapping("/{reviewId}/replies")
    public ResponseEntity<StaffCommentResponse> replyToReview(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable BigInteger reviewId,
            @Valid @RequestBody StaffCommentRequest request) {
        StaffCommentResponse response = adminStaffCommentService.replyToReview(currentUserId(jwt), reviewId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore())
                .location(URI.create("/api/admin/staff-comments/" + response.id()))
                .body(response);
    }

    @DeleteMapping("/{reviewId}")
    public ResponseEntity<Void> deleteReview(@PathVariable BigInteger reviewId) {
        adminReviewCommandService.delete(reviewId);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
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
