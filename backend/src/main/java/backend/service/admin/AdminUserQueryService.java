package backend.service.admin;

import backend.dto.admin.AdminUserDetailResponse;
import backend.dto.admin.AdminUserListResponse;
import backend.dto.admin.AdminUserSummaryResponse;
import backend.entity.User;
import backend.enums.Role;
import backend.exception.ResourceNotFoundException;
import backend.repository.TwoFactorCredentialRepository;
import backend.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Read side of admin user management. List projections never touch encrypted profile/address columns.
 */
@Slf4j
@Service
public class AdminUserQueryService {

    private static final int MAX_PAGE_SIZE = 50;

    private final UserRepository userRepository;
    private final TwoFactorCredentialRepository twoFactorCredentialRepository;

    public AdminUserQueryService(
            UserRepository userRepository,
            TwoFactorCredentialRepository twoFactorCredentialRepository) {
        this.userRepository = userRepository;
        this.twoFactorCredentialRepository = twoFactorCredentialRepository;
    }

    /**
     * @param role   optional {@code ADMIN} or {@code USER}
     * @param status optional {@code active} or {@code deleted}
     */
    @Transactional(readOnly = true)
    public AdminUserListResponse list(String role, String status, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Specification<User> spec = Specification.allOf(
                hasRole(parseRole(role)),
                hasStatus(status));
        Page<User> result = userRepository.findAll(
                spec, PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt")));
        List<AdminUserSummaryResponse> items = result.getContent().stream()
                .map(AdminUserQueryService::toSummary)
                .toList();
        return new AdminUserListResponse(
                items, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    /**
     * @param actorId admin who opened the record
     * @param userId  target account
     */
    @Transactional(readOnly = true)
    public AdminUserDetailResponse get(UUID actorId, UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        log.info("Admin user detail accessed [actor={}, target={}, reason=support]", actorId, userId);
        boolean twoFactorEnabled = twoFactorCredentialRepository.existsByUserIdAndEnabledTrue(userId);
        return toDetail(user, twoFactorEnabled);
    }

    private static Specification<User> hasRole(Role role) {
        if (role == null) {
            return Specification.unrestricted();
        }
        return (root, query, cb) -> cb.equal(root.get("authority").get("role"), role);
    }

    private static Specification<User> hasStatus(String status) {
        if (status == null || status.isBlank()) {
            return Specification.unrestricted();
        }
        String normalized = status.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "active" -> (root, query, cb) -> cb.isNull(root.get("deletedAt"));
            case "deleted" -> (root, query, cb) -> cb.isNotNull(root.get("deletedAt"));
            default -> throw new IllegalArgumentException("Unknown user status");
        };
    }

    private static Role parseRole(String role) {
        if (role == null || role.isBlank()) {
            return null;
        }
        String normalized = role.trim().toUpperCase(Locale.ROOT);
        if ("ADMIN".equals(normalized) || "USER".equals(normalized)) {
            return Role.valueOf(normalized);
        }
        throw new IllegalArgumentException("Unknown role");
    }

    private static AdminUserSummaryResponse toSummary(User user) {
        Role role = user.getAuthority() == null ? null : user.getAuthority().getRole();
        return new AdminUserSummaryResponse(
                user.getId(),
                user.getEmail(),
                user.getUsername(),
                role == null ? null : role.name(),
                user.getCreatedAt(),
                user.getDeletedAt() == null);
    }

    private static AdminUserDetailResponse toDetail(User user, boolean twoFactorEnabled) {
        Role role = user.getAuthority() == null ? null : user.getAuthority().getRole();
        return new AdminUserDetailResponse(
                user.getId(),
                user.getEmail(),
                user.getUsername(),
                role == null ? null : role.name(),
                user.getCreatedAt(),
                user.getDeletedAt(),
                user.getDeletedAt() == null,
                twoFactorEnabled);
    }
}
