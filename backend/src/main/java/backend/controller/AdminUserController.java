package backend.controller;

import backend.dto.admin.AdminUserDetailResponse;
import backend.dto.admin.AdminUserListResponse;
import backend.dto.admin.AdminUserPatchRequest;
import backend.security.AuthenticatedUserIdResolver;
import backend.service.admin.AdminUserCommandService;
import backend.service.admin.AdminUserQueryService;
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

import java.util.UUID;

/**
 * ADMIN-only user directory and role assignment. Paths sit under {@code /api/admin/**}.
 */
@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasAuthority('ADMIN')")
public class AdminUserController {

    private final AdminUserQueryService adminUserQueryService;
    private final AdminUserCommandService adminUserCommandService;
    private final AuthenticatedUserIdResolver authenticatedUserIdResolver;

    public AdminUserController(
            AdminUserQueryService adminUserQueryService,
            AdminUserCommandService adminUserCommandService,
            AuthenticatedUserIdResolver authenticatedUserIdResolver) {
        this.adminUserQueryService = adminUserQueryService;
        this.adminUserCommandService = adminUserCommandService;
        this.authenticatedUserIdResolver = authenticatedUserIdResolver;
    }

    @GetMapping
    public ResponseEntity<AdminUserListResponse> listUsers(
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(adminUserQueryService.list(role, status, page, size));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<AdminUserDetailResponse> getUser(@PathVariable UUID userId) {
        UUID actorId = authenticatedUserIdResolver.findCurrentUserId()
                .orElseThrow(() -> new IllegalStateException("Authenticated admin required"));
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(adminUserQueryService.get(actorId, userId));
    }

    @PatchMapping("/{userId}")
    public ResponseEntity<AdminUserDetailResponse> patchUser(
            @PathVariable UUID userId,
            @Valid @RequestBody AdminUserPatchRequest request) {
        UUID actorId = authenticatedUserIdResolver.findCurrentUserId()
                .orElseThrow(() -> new IllegalStateException("Authenticated admin required"));
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(adminUserCommandService.patchRole(actorId, userId, request));
    }
}
