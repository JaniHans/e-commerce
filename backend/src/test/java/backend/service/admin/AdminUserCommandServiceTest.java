package backend.service.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.dto.admin.AdminUserPatchRequest;
import backend.entity.Authority;
import backend.entity.User;
import backend.enums.Role;
import backend.exception.LastAdminRemovalException;
import backend.exception.ResourceNotFoundException;
import backend.repository.RefreshTokenRepository;
import backend.repository.TwoFactorCredentialRepository;
import backend.repository.UserRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AdminUserCommandServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private TwoFactorCredentialRepository twoFactorCredentialRepository;

    private AdminUserCommandService commandService;

    @BeforeEach
    void setUp() {
        commandService = new AdminUserCommandService(
                userRepository, refreshTokenRepository, twoFactorCredentialRepository);
    }

    @Test
    void roleChangeWritesAuthorityAndRevokesRefreshTokens() {
        UUID actor = UUID.randomUUID();
        User target = user(Role.USER);
        when(userRepository.findById(target.getId())).thenReturn(Optional.of(target));
        when(userRepository.save(target)).thenReturn(target);
        when(twoFactorCredentialRepository.existsByUserIdAndEnabledTrue(target.getId())).thenReturn(false);

        var response = commandService.patchRole(actor, target.getId(), new AdminUserPatchRequest("ADMIN"));

        assertThat(target.getAuthority().getRole()).isEqualTo(Role.ADMIN);
        assertThat(response.role()).isEqualTo("ADMIN");
        verify(refreshTokenRepository).revokeAllActiveTokensForUser(eq(target.getId()), any(Instant.class));
    }

    @Test
    void lastAdminCannotBeDemoted() {
        UUID actor = UUID.randomUUID();
        User lastAdmin = user(Role.ADMIN);
        when(userRepository.findById(lastAdmin.getId())).thenReturn(Optional.of(lastAdmin));
        when(userRepository.countByAuthority_RoleAndDeletedAtIsNull(Role.ADMIN)).thenReturn(1L);

        assertThatThrownBy(() -> commandService.patchRole(
                actor, lastAdmin.getId(), new AdminUserPatchRequest("USER")))
                .isInstanceOf(LastAdminRemovalException.class);

        verify(refreshTokenRepository, never()).revokeAllActiveTokensForUser(any(), any());
        assertThat(lastAdmin.getAuthority().getRole()).isEqualTo(Role.ADMIN);
    }

    @Test
    void missingUserIsNotFound() {
        UUID missing = UUID.randomUUID();
        when(userRepository.findById(missing)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> commandService.patchRole(
                UUID.randomUUID(), missing, new AdminUserPatchRequest("USER")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void guestRoleIsRejected() {
        User target = user(Role.USER);
        when(userRepository.findById(target.getId())).thenReturn(Optional.of(target));

        assertThatThrownBy(() -> commandService.patchRole(
                UUID.randomUUID(), target.getId(), new AdminUserPatchRequest("GUEST_USER")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Unknown role");
    }

    private static User user(Role role) {
        Authority authority = new Authority();
        authority.setRole(role);
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("target@example.test");
        user.setAuthority(authority);
        return user;
    }
}
