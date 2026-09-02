package backend.controller;

import backend.config.JwtProperties;
import backend.dto.login.user.LoginResponse;
import backend.dto.login.user.RefreshTokenDto;
import backend.dto.twofactor.TwoFactorVerifyRequest;
import backend.entity.User;
import backend.repository.UserRepository;
import backend.security.twofactor.TwoFactorVerifyRateLimiter;
import backend.service.AuthCookieService;
import backend.service.GreetingName;
import backend.service.JwtTokenService;
import backend.service.RefreshTokenService;
import backend.service.twofactor.TwoFactorChallengeService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Second-factor verification endpoint that converges the 2FA ceremony onto the same final
 * app session as password and OAuth login.
 * <p>
 * The endpoint is reachable without an app JWT (it is gated by the single-use challenge),
 * and only after the challenge is verified and consumed does it issue the access token and
 * set the refresh cookie.
 * </p>
 */
@RestController
@RequestMapping("/api")
public class TwoFactorAuthController {

    private final TwoFactorChallengeService challengeService;
    private final UserRepository userRepository;
    private final JwtTokenService jwtTokenService;
    private final RefreshTokenService refreshTokenService;
    private final AuthCookieService authCookieService;
    private final JwtProperties jwtProperties;
    private final TwoFactorVerifyRateLimiter rateLimiter;

    public TwoFactorAuthController(
            TwoFactorChallengeService challengeService,
            UserRepository userRepository,
            JwtTokenService jwtTokenService,
            RefreshTokenService refreshTokenService,
            AuthCookieService authCookieService,
            JwtProperties jwtProperties,
            TwoFactorVerifyRateLimiter rateLimiter) {
        this.challengeService = challengeService;
        this.userRepository = userRepository;
        this.jwtTokenService = jwtTokenService;
        this.refreshTokenService = refreshTokenService;
        this.authCookieService = authCookieService;
        this.jwtProperties = jwtProperties;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/auth/2fa/verify")
    public ResponseEntity<LoginResponse> verify(
            @RequestBody @Valid TwoFactorVerifyRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        rateLimiter.checkAndRecord(httpRequest.getRemoteAddr());
        UUID userId = challengeService.verifyAndConsume(request.challengeId(), request.code());
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + userId));

        String accessToken = jwtTokenService.generateAccessTokenOnRefresh(user);
        RefreshTokenDto tokenDto = refreshTokenService.issueInitialRefreshToken(userId);
        authCookieService.addCookieForTheBrowser(tokenDto, httpResponse);

        LoginResponse response = new LoginResponse(
                userId.toString(),
                accessToken,
                "Bearer",
                jwtProperties.getAccessExpiry().getSeconds(),
                "You are logged in",
                true,
                user.getAuthority().getRole().toString(),
                false,
                null,
                false,
                GreetingName.firstNameOf(user));
        return ResponseEntity.ok(response);
    }
}
