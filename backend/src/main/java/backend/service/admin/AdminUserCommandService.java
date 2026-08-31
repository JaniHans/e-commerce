package backend.service.admin;

import backend.dto.admin.AdminUserDetailResponse;
import backend.dto.admin.AdminUserPatchRequest;
import backend.entity.Authority;
import backend.entity.User;
import backend.enums.Role;
import backend.exception.LastAdminRemovalException;
import backend.exception.ResourceNotFoundException;
import backend.repository.RefreshTokenRepository;
import backend.repository.TwoFactorCredentialRepository;
import backend.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

/**
 * Role assignment for registered accounts. Refresh tokens are revoked so the previous
 * role cannot survive in a live session.
 */
@Slf4j
@Service
public class AdminUserCommandService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final TwoFactorCredentialRepository twoFactorCredentialRepository;

    public AdminUserCommandService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            TwoFactorCredentialRepository twoFactorCredentialRepository) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.twoFactorCredentialRepository = twoFactorCredentialRepository;
    }

    /**
     * @param actorId admin performing the change
     * @param userId  target account
     * @param request new role
     */
    @Transactional
    public AdminUserDetailResponse patchRole(UUID actorId, UUID userId, AdminUserPatchRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Authority authority = user.getAuthority();
        if (authority == null) {
            throw new ResourceNotFoundException("User not found");
        }
        Role newRole = parseAssignableRole(request.role());
        Role oldRole = authority.getRole();
        if (oldRole == newRole) {
            return toDetail(user);
        }
        if (oldRole == Role.ADMIN && newRole != Role.ADMIN) {
            long remainingAdmins = userRepository.countByAuthority_RoleAndDeletedAtIsNull(Role.ADMIN);
            if (remainingAdmins <= 1) {
                throw new LastAdminRemovalException();
            }
        }
        authority.setRole(newRole);
        userRepository.save(user);
        refreshTokenRepository.revokeAllActiveTokensForUser(userId, Instant.now());
        log.info(
                "Admin role changed [actor={}, target={}, oldRole={}, newRole={}]",
                actorId, userId, oldRole, newRole);
        return toDetail(user);
    }

    private static Role parseAssignableRole(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Unknown role");
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if ("ADMIN".equals(normalized) || "USER".equals(normalized)) {
            return Role.valueOf(normalized);
        }
        throw new IllegalArgumentException("Unknown role");
    }

    private AdminUserDetailResponse toDetail(User user) {
        Role role = user.getAuthority() == null ? null : user.getAuthority().getRole();
        boolean twoFactorEnabled = twoFactorCredentialRepository.existsByUserIdAndEnabledTrue(user.getId());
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
