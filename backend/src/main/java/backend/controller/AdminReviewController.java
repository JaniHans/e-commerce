package backend.controller;

import backend.dto.review.AdminReviewListResponse;
import backend.dto.review.AdminReviewPatchRequest;
import backend.dto.review.AdminReviewResponse;
import backend.service.review.AdminReviewCommandService;
import backend.service.review.AdminReviewQueryService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigInteger;

/**
 * ADMIN-only review moderation. Paths sit under {@code /api/admin/**}.
 */
@RestController
@RequestMapping("/api/admin/reviews")
@PreAuthorize("hasAuthority('ADMIN')")
public class AdminReviewController {

    private final AdminReviewQueryService adminReviewQueryService;
    private final AdminReviewCommandService adminReviewCommandService;

    public AdminReviewController(
            AdminReviewQueryService adminReviewQueryService,
            AdminReviewCommandService adminReviewCommandService) {
        this.adminReviewQueryService = adminReviewQueryService;
        this.adminReviewCommandService = adminReviewCommandService;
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
}
