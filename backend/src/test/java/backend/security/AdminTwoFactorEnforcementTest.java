package backend.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import backend.config.JwtProperties;
import backend.config.SecurityProperties;
import backend.config.TwoFactorProperties;
import backend.dto.login.user.LoginRequest;
import backend.dto.login.user.LoginResponse;
import backend.entity.Authority;
import backend.entity.User;
import backend.enums.Role;
import backend.exception.GlobalExceptionHandler;
import backend.repository.TwoFactorCredentialRepository;
import backend.service.AuthService;
import backend.service.JwtTokenService;
import backend.service.twofactor.TwoFactorChallengeService;
import tools.jackson.databind.json.JsonMapper;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin 2FA enforcement across password login and {@code /api/admin/**}.
 * OAuth enrolment is covered by {@code OAuth2LoginSuccessHandlerTest}.
 */
@ExtendWith(MockitoExtension.class)
class AdminTwoFactorEnforcementTest {

    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private TwoFactorCredentialRepository twoFactorCredentialRepository;
    @Mock
    private TwoFactorChallengeService twoFactorChallengeService;
    @Mock
    private JwtTokenService jwtTokenService;

    private AuthService authService;
    private MockMvc adminMvc;

    @BeforeEach
    void setUp() {
        JwtProperties jwtProperties = new JwtProperties();
        jwtProperties.setAccessExpiry(Duration.ofMinutes(15));
        TwoFactorProperties twoFactorProperties = new TwoFactorProperties();
        twoFactorProperties.setChallengeTtl(Duration.ofSeconds(60));
        SecurityProperties securityProperties = new SecurityProperties();
        securityProperties.setAdmin2faRequired(true);

        authService = new AuthService(
                authenticationManager,
                null,
                null,
                null,
                null,
                jwtTokenService,
                jwtProperties,
                null,
                twoFactorCredentialRepository,
                twoFactorChallengeService,
                twoFactorProperties,
                securityProperties);

        adminMvc = MockMvcBuilders.standaloneSetup(new AdminPingController())
                .addFilters(new AdminTwoFactorEnrollmentFilter(
                        securityProperties, twoFactorCredentialRepository, JsonMapper.builder().build()))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void adminWithoutTwoFactorGetsEnrolmentScopedAccessTokenAndNoChallenge() {
        UUID userId = UUID.randomUUID();
        Authentication authentication = new UsernamePasswordAuthenticationToken(adminUser(userId), null);
        when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(authentication);
        when(twoFactorCredentialRepository.existsByUserIdAndEnabledTrue(userId)).thenReturn(false);
        when(jwtTokenService.generateAccessTokenOnLogin(authentication)).thenReturn("enrolment-token");

        LoginResponse response = authService.login(new LoginRequest("admin@example.test", "ValidPassword123!"));

        assertThat(response.isAdminTwoFactorEnrollmentRequired()).isTrue();
        assertThat(response.isTwoFactorRequired()).isFalse();
        assertThat(response.getAccessToken()).isEqualTo("enrolment-token");
        assertThat(response.getChallengeId()).isNull();
        verify(twoFactorChallengeService, never()).createLoginChallenge(any());
    }

    @Test
    void adminWithTwoFactorEnabledGetsChallengeAndNoAccessToken() {
        UUID userId = UUID.randomUUID();
        Authentication authentication = new UsernamePasswordAuthenticationToken(adminUser(userId), null);
        when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(authentication);
        when(twoFactorCredentialRepository.existsByUserIdAndEnabledTrue(userId)).thenReturn(true);
        when(twoFactorChallengeService.createLoginChallenge(userId)).thenReturn("challenge-id");

        LoginResponse response = authService.login(new LoginRequest("admin@example.test", "ValidPassword123!"));

        assertThat(response.isTwoFactorRequired()).isTrue();
        assertThat(response.getAccessToken()).isNull();
        assertThat(response.isAdminTwoFactorEnrollmentRequired()).isFalse();
    }

    @Test
    void shopperWithoutTwoFactorIsUnaffected() {
        UUID userId = UUID.randomUUID();
        Authentication authentication = new UsernamePasswordAuthenticationToken(shopper(userId), null);
        when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(authentication);
        when(twoFactorCredentialRepository.existsByUserIdAndEnabledTrue(userId)).thenReturn(false);
        when(jwtTokenService.generateAccessTokenOnLogin(authentication)).thenReturn("access-token");

        LoginResponse response = authService.login(new LoginRequest("shopper@example.test", "ValidPassword123!"));

        assertThat(response.isAdminTwoFactorEnrollmentRequired()).isFalse();
        assertThat(response.getAccessToken()).isEqualTo("access-token");
    }

    @Test
    void adminApiWithoutCompletedEnrolmentReturnsAdmin2faRequired() throws Exception {
        UUID userId = UUID.randomUUID();
        when(twoFactorCredentialRepository.existsByUserIdAndEnabledTrue(userId)).thenReturn(false);
        SecurityContextHolder.getContext().setAuthentication(adminJwt(userId));

        adminMvc.perform(get("/api/admin/ping"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ADMIN_2FA_REQUIRED"));
    }

    @Test
    void adminApiWithEnabledTwoFactorIsAllowed() throws Exception {
        UUID userId = UUID.randomUUID();
        when(twoFactorCredentialRepository.existsByUserIdAndEnabledTrue(userId)).thenReturn(true);
        SecurityContextHolder.getContext().setAuthentication(adminJwt(userId));

        adminMvc.perform(get("/api/admin/ping"))
                .andExpect(status().isOk());
    }

    private static SecurityUser adminUser(UUID userId) {
        Authority authority = new Authority();
        authority.setRole(Role.ADMIN);
        User user = new User();
        user.setId(userId);
        user.setEmail("admin@example.test");
        user.setAuthority(authority);
        return new SecurityUser(user, "hash");
    }

    private static SecurityUser shopper(UUID userId) {
        Authority authority = new Authority();
        authority.setRole(Role.USER);
        User user = new User();
        user.setId(userId);
        user.setEmail("shopper@example.test");
        user.setAuthority(authority);
        return new SecurityUser(user, "hash");
    }

    private static JwtAuthenticationToken adminJwt(UUID userId) {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .subject(userId.toString())
                .claim("Role", "ADMIN")
                .build();
        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ADMIN")));
    }

    @RestController
    static class AdminPingController {
        @GetMapping("/api/admin/ping")
        String ping() {
            return "ok";
        }
    }
}
