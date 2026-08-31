package backend.security.oauth;

import backend.config.OAuthLoginProperties;
import backend.config.SecurityProperties;
import backend.dto.login.user.RefreshTokenDto;
import backend.entity.User;
import backend.enums.Role;
import backend.repository.TwoFactorCredentialRepository;
import backend.service.AuthCookieService;
import backend.service.OAuthAccountService;
import backend.service.RefreshTokenService;
import backend.service.twofactor.TwoFactorChallengeService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Component
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {

    private final OAuthAccountService oAuthAccountService;
    private final RefreshTokenService refreshTokenService;
    private final AuthCookieService authCookieService;
    private final OAuthLoginProperties oAuthLoginProperties;
    private final OAuth2LoginFailureHandler failureHandler;
    private final TwoFactorCredentialRepository twoFactorCredentialRepository;
    private final TwoFactorChallengeService twoFactorChallengeService;
    private final SecurityProperties securityProperties;

    public OAuth2LoginSuccessHandler(
            OAuthAccountService oAuthAccountService,
            RefreshTokenService refreshTokenService,
            AuthCookieService authCookieService,
            OAuthLoginProperties oAuthLoginProperties,
            OAuth2LoginFailureHandler failureHandler,
            TwoFactorCredentialRepository twoFactorCredentialRepository,
            TwoFactorChallengeService twoFactorChallengeService,
            SecurityProperties securityProperties) {
        this.oAuthAccountService = oAuthAccountService;
        this.refreshTokenService = refreshTokenService;
        this.authCookieService = authCookieService;
        this.oAuthLoginProperties = oAuthLoginProperties;
        this.failureHandler = failureHandler;
        this.twoFactorCredentialRepository = twoFactorCredentialRepository;
        this.twoFactorChallengeService = twoFactorChallengeService;
        this.securityProperties = securityProperties;
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication) throws IOException, ServletException {
        try {
            // 1. Convert Google's authenticated principal into the app's internal User aggregate.
            User user = oAuthAccountService.resolveInternalUser(authentication);

            // 2. App-level 2FA applies after OAuth too: if enabled, do not issue any app credential.
            //    Mint a single-use challenge and hand the browser to the second-factor page instead.
            if (twoFactorCredentialRepository.existsByUserIdAndEnabledTrue(user.getId())) {
                String challengeId = twoFactorChallengeService.createLoginChallenge(user.getId());
                String redirectUrl = oAuthLoginProperties.getTwoFactorRedirectUrl()
                        + "?challenge=" + URLEncoder.encode(challengeId, StandardCharsets.UTF_8);
                response.sendRedirect(redirectUrl);
                return;
            }

            // 3. Issue the same app refresh token used by password login; Google tokens are not app tokens.
            RefreshTokenDto refreshToken = refreshTokenService.issueInitialRefreshToken(user.getId());

            // 4. Store refresh token in an HttpOnly cookie before handing the browser back to React.
            authCookieService.addCookieForTheBrowser(refreshToken, response);

            // 5. React will call /api/auth/refresh from this route to recover the access-token session.
            //    Admins who still need TOTP are flagged so the client can send them to /2fa/setup.
            //    /api/admin/** stays blocked by AdminTwoFactorEnrollmentFilter until enrolment completes.
            response.sendRedirect(buildSuccessRedirectUrl(authentication, user, requiresAdminEnrolment(user)));
        } catch (AuthenticationException exception) {
            failureHandler.onAuthenticationFailure(request, response, exception);
        } catch (RuntimeException exception) {
            failureHandler.onAuthenticationFailure(
                    request,
                    response,
                    new AuthenticationServiceException("OAuth login failed", exception));
        }
    }

    /**
     * Appends optional display-name hints from OIDC ({@code given_name}, email) and the app username.
     * The frontend picks {@code firstName ?? username ?? email} for Welcome; these are not auth credentials.
     */
    private String buildSuccessRedirectUrl(
            Authentication authentication, User user, boolean adminEnrolmentRequired) {
        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(oAuthLoginProperties.getSuccessRedirectUrl());

        if (authentication.getPrincipal() instanceof OidcUser oidcUser) {
            addQueryParamIfPresent(builder, "firstName", oidcUser.getGivenName());
            addQueryParamIfPresent(builder, "email", oidcUser.getEmail());
        }
        addQueryParamIfPresent(builder, "username", user.getUsername());
        if (adminEnrolmentRequired) {
            builder.queryParam("admin2fa", "required");
        }

        return builder.encode().build().toUriString();
    }

    private boolean requiresAdminEnrolment(User user) {
        if (!Boolean.TRUE.equals(securityProperties.getAdmin2faRequired())) {
            return false;
        }
        return user.getAuthority() != null && user.getAuthority().getRole() == Role.ADMIN;
    }

    private static void addQueryParamIfPresent(UriComponentsBuilder builder, String name, String value) {
        if (value != null && !value.isBlank()) {
            builder.queryParam(name, value.trim());
        }
    }
}
