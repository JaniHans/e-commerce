package backend.security.oauth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.config.OAuthLoginProperties;
import backend.config.SecurityProperties;
import backend.dto.login.user.RefreshTokenDto;
import backend.entity.Authority;
import backend.entity.User;
import backend.enums.Role;
import backend.repository.TwoFactorCredentialRepository;
import backend.service.AuthCookieTestSupport;
import backend.service.OAuthAccountService;
import backend.service.RefreshTokenService;
import backend.service.twofactor.TwoFactorChallengeService;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

/**
 * Verifies that app-level 2FA gates the OAuth login handoff exactly like the password flow:
 * a 2FA-enabled user must receive NO refresh cookie and must be redirected to the second-factor
 * page with only an opaque challenge id, never an app credential, in the URL.
 */
class OAuth2LoginSuccessHandlerTest {

    private OAuthAccountService oAuthAccountService;
    private RefreshTokenService refreshTokenService;
    private OAuth2LoginFailureHandler failureHandler;
    private TwoFactorCredentialRepository twoFactorCredentialRepository;
    private TwoFactorChallengeService twoFactorChallengeService;
    private OAuth2LoginSuccessHandler handler;

    @BeforeEach
    void setUp() {
        oAuthAccountService = mock(OAuthAccountService.class);
        refreshTokenService = mock(RefreshTokenService.class);
        failureHandler = mock(OAuth2LoginFailureHandler.class);
        twoFactorCredentialRepository = mock(TwoFactorCredentialRepository.class);
        twoFactorChallengeService = mock(TwoFactorChallengeService.class);

        OAuthLoginProperties oAuthLoginProperties = new OAuthLoginProperties();
        oAuthLoginProperties.setSuccessRedirectUrl("http://localhost:5173/oauth/callback");
        oAuthLoginProperties.setFailureRedirectUrl("http://localhost:5173/login?oauth=failed");
        oAuthLoginProperties.setTwoFactorRedirectUrl("http://localhost:5173/2fa/verify");
        SecurityProperties securityProperties = new SecurityProperties();
        securityProperties.setAdmin2faRequired(true);

        handler = new OAuth2LoginSuccessHandler(
                oAuthAccountService,
                refreshTokenService,
                AuthCookieTestSupport.insecure(),
                oAuthLoginProperties,
                failureHandler,
                twoFactorCredentialRepository,
                twoFactorChallengeService,
                securityProperties);
    }

    @Test
    void userWithoutTwoFactorGetsRefreshCookieAndRedirectsToSuccessUrl() throws Exception {
        UUID userId = UUID.randomUUID();
        User user = userWithId(userId);
        Authentication authentication = mock(Authentication.class);
        when(oAuthAccountService.resolveInternalUser(authentication)).thenReturn(user);
        when(twoFactorCredentialRepository.existsByUserIdAndEnabledTrue(userId)).thenReturn(false);
        when(refreshTokenService.issueInitialRefreshToken(userId))
                .thenReturn(new RefreshTokenDto("refresh-token", Duration.ofDays(7)));

        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(request, response, authentication);

        assertThat(response.getCookie("refresh")).isNotNull();
        assertThat(response.getCookie("refresh").getValue()).isEqualTo("refresh-token");
        assertThat(response.getCookie("refresh").isHttpOnly()).isTrue();
        assertThat(response.getRedirectedUrl()).isEqualTo("http://localhost:5173/oauth/callback");
        verify(twoFactorChallengeService, never()).createLoginChallenge(any());
    }

    @Test
    void successRedirectIncludesOidcGivenNameAndEmailForFrontendGreeting() throws Exception {
        UUID userId = UUID.randomUUID();
        User user = userWithId(userId);
        user.setUsername("shopper");

        OidcUser oidcUser = mock(OidcUser.class);
        when(oidcUser.getGivenName()).thenReturn("Ada");
        when(oidcUser.getEmail()).thenReturn("ada@example.test");

        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(oidcUser);
        when(oAuthAccountService.resolveInternalUser(authentication)).thenReturn(user);
        when(twoFactorCredentialRepository.existsByUserIdAndEnabledTrue(userId)).thenReturn(false);
        when(refreshTokenService.issueInitialRefreshToken(userId))
                .thenReturn(new RefreshTokenDto("refresh-token", Duration.ofDays(7)));

        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(request, response, authentication);

        assertThat(response.getRedirectedUrl())
                .isEqualTo("http://localhost:5173/oauth/callback?firstName=Ada&email=ada@example.test&username=shopper");
    }

    @Test
    void userWithTwoFactorGetsNoCookieAndRedirectsToChallengeVerifyUrl() throws Exception {
        UUID userId = UUID.randomUUID();
        User user = userWithId(userId);
        Authentication authentication = mock(Authentication.class);
        when(oAuthAccountService.resolveInternalUser(authentication)).thenReturn(user);
        when(twoFactorCredentialRepository.existsByUserIdAndEnabledTrue(userId)).thenReturn(true);
        when(twoFactorChallengeService.createLoginChallenge(userId)).thenReturn("opaque-challenge-id");

        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(request, response, authentication);

        assertThat(response.getCookie("refresh")).isNull();
        assertThat(response.getRedirectedUrl())
                .isEqualTo("http://localhost:5173/2fa/verify?challenge=opaque-challenge-id");
        verify(refreshTokenService, never()).issueInitialRefreshToken(any());
    }

    @Test
    void adminWithoutTwoFactorGetsRefreshCookieAndEnrolmentFlagOnRedirect() throws Exception {
        UUID userId = UUID.randomUUID();
        User user = userWithId(userId);
        Authority authority = new Authority();
        authority.setRole(Role.ADMIN);
        user.setAuthority(authority);
        Authentication authentication = mock(Authentication.class);
        when(oAuthAccountService.resolveInternalUser(authentication)).thenReturn(user);
        when(twoFactorCredentialRepository.existsByUserIdAndEnabledTrue(userId)).thenReturn(false);
        when(refreshTokenService.issueInitialRefreshToken(userId))
                .thenReturn(new RefreshTokenDto("refresh-token", Duration.ofDays(7)));

        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(request, response, authentication);

        assertThat(response.getCookie("refresh")).isNotNull();
        assertThat(response.getRedirectedUrl()).contains("admin2fa=required");
        verify(twoFactorChallengeService, never()).createLoginChallenge(any());
    }

    @Test
    void resolutionFailureDelegatesToFailureHandlerWithoutIssuingACookie() throws Exception {
        Authentication authentication = mock(Authentication.class);
        when(oAuthAccountService.resolveInternalUser(authentication))
                .thenThrow(new org.springframework.security.authentication.BadCredentialsException("no matching user"));

        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(request, response, authentication);

        assertThat(response.getCookie("refresh")).isNull();
        verify(failureHandler).onAuthenticationFailure(
                org.mockito.ArgumentMatchers.eq(request),
                org.mockito.ArgumentMatchers.eq(response),
                org.mockito.ArgumentMatchers.any(AuthenticationException.class));
    }

    private static User userWithId(UUID userId) {
        User user = new User();
        user.setId(userId);
        return user;
    }
}
