package backend.controller;

import backend.dto.review.StaffCommentRequest;
import backend.dto.review.StaffCommentResponse;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigInteger;
import java.net.URI;
import java.util.UUID;

/**
 * ADMIN store comments on a product, independent of customer reviews.
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasAuthority('ADMIN')")
public class AdminStaffCommentController {

    private final AdminStaffCommentService adminStaffCommentService;

    public AdminStaffCommentController(AdminStaffCommentService adminStaffCommentService) {
        this.adminStaffCommentService = adminStaffCommentService;
    }

    @PostMapping("/products/{productId}/comments")
    public ResponseEntity<StaffCommentResponse> commentOnProduct(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable BigInteger productId,
            @Valid @RequestBody StaffCommentRequest request) {
        StaffCommentResponse response =
                adminStaffCommentService.commentOnProduct(currentUserId(jwt), productId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore())
                .location(URI.create("/api/admin/staff-comments/" + response.id()))
                .body(response);
    }

    @DeleteMapping("/staff-comments/{commentId}")
    public ResponseEntity<Void> deleteStaffComment(@PathVariable BigInteger commentId) {
        adminStaffCommentService.deleteComment(commentId);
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
