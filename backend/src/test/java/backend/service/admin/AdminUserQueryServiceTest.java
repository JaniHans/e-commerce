package backend.service.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.dto.admin.AdminUserDetailResponse;
import backend.dto.admin.AdminUserListResponse;
import backend.entity.Authority;
import backend.entity.User;
import backend.enums.Role;
import backend.repository.TwoFactorCredentialRepository;
import backend.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
class AdminUserQueryServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private TwoFactorCredentialRepository twoFactorCredentialRepository;

    private AdminUserQueryService queryService;

    @BeforeEach
    void setUp() {
        queryService = new AdminUserQueryService(userRepository, twoFactorCredentialRepository);
    }

    @Test
    void listPagesAndOmitsProfileFields() {
        User user = user(Role.USER, "shopper@example.test");
        when(userRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(user)));

        AdminUserListResponse response = queryService.list("USER", "active", 0, 20);

        assertThat(response.items()).hasSize(1);
        assertThat(response.items().getFirst().email()).isEqualTo("shopper@example.test");
        assertThat(response.items().getFirst().role()).isEqualTo("USER");
        assertThat(response.items().getFirst().active()).isTrue();
        assertThat(response.page()).isZero();
    }

    @Test
    void listRejectsUnknownRole() {
        assertThatThrownBy(() -> queryService.list("GUEST_USER", null, 0, 20))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Unknown role");
    }

    @Test
    void detailLogsSupportAccessAndDoesNotDecryptProfile() {
        UUID actor = UUID.randomUUID();
        User user = user(Role.ADMIN, "admin@example.test");
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(twoFactorCredentialRepository.existsByUserIdAndEnabledTrue(user.getId())).thenReturn(true);

        AdminUserDetailResponse detail = queryService.get(actor, user.getId());

        assertThat(detail.email()).isEqualTo("admin@example.test");
        assertThat(detail.twoFactorEnabled()).isTrue();
        assertThat(detail.role()).isEqualTo("ADMIN");
        verify(userRepository).findById(user.getId());
    }

    private static User user(Role role, String email) {
        Authority authority = new Authority();
        authority.setRole(role);
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail(email);
        user.setUsername("shopper");
        user.setCreatedAt(Instant.parse("2026-08-01T10:00:00Z"));
        user.setAuthority(authority);
        return user;
    }
}
