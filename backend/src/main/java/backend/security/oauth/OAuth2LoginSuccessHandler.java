package backend.security.oauth;

import backend.config.OAuthLoginProperties;
import backend.dto.login.user.RefreshTokenDto;
import backend.entity.User;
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
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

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

    public OAuth2LoginSuccessHandler(
            OAuthAccountService oAuthAccountService,
            RefreshTokenService refreshTokenService,
            AuthCookieService authCookieService,
            OAuthLoginProperties oAuthLoginProperties,
            OAuth2LoginFailureHandler failureHandler,
            TwoFactorCredentialRepository twoFactorCredentialRepository,
            TwoFactorChallengeService twoFactorChallengeService) {
        this.oAuthAccountService = oAuthAccountService;
        this.refreshTokenService = refreshTokenService;
        this.authCookieService = authCookieService;
        this.oAuthLoginProperties = oAuthLoginProperties;
        this.failureHandler = failureHandler;
        this.twoFactorCredentialRepository = twoFactorCredentialRepository;
        this.twoFactorChallengeService = twoFactorChallengeService;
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

            // 3. No 2FA: issue the same app refresh token used by password login; Google tokens are not app tokens.
            RefreshTokenDto refreshToken = refreshTokenService.issueInitialRefreshToken(user.getId());

            // 4. Store refresh token in an HttpOnly cookie before handing the browser back to React.
            authCookieService.addCookieForTheBrowser(refreshToken, response);

            // 5. React will call /api/auth/refresh from this route to recover the normal access-token session.
            response.sendRedirect(oAuthLoginProperties.getSuccessRedirectUrl());
        } catch (AuthenticationException exception) {
            failureHandler.onAuthenticationFailure(request, response, exception);
        } catch (RuntimeException exception) {
            failureHandler.onAuthenticationFailure(
                    request,
                    response,
                    new AuthenticationServiceException("OAuth login failed", exception));
        }
    }
}
