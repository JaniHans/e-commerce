package backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import backend.config.JwtProperties;
import backend.dto.login.user.RefreshTokenDto;
import backend.entity.Authority;
import backend.entity.User;
import backend.enums.Role;
import backend.exception.GlobalExceptionHandler;
import backend.exception.TwoFactorChallengeException;
import backend.exception.TwoFactorRateLimitExceededException;
import backend.repository.UserRepository;
import backend.security.twofactor.TwoFactorVerifyRateLimiter;
import backend.service.AuthCookieService;
import backend.service.AuthCookieTestSupport;
import backend.service.JwtTokenService;
import backend.service.RefreshTokenService;
import backend.service.twofactor.TwoFactorChallengeService;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

/**
 * HTTP-level tests for the second-factor login verify endpoint, covering exactly the
 * regressions the 2FA testing plan calls for: a successful verify sets the refresh cookie
 * and returns a full session, while a failed verify sets NO cookie and returns a generic
 * {@code 401}. Per-IP rate limiting is also exercised at the HTTP layer.
 */
class TwoFactorAuthControllerTest {

    private TwoFactorChallengeService challengeService;
    private UserRepository userRepository;
    private JwtTokenService jwtTokenService;
    private RefreshTokenService refreshTokenService;
    private TwoFactorVerifyRateLimiter rateLimiter;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        challengeService = mock(TwoFactorChallengeService.class);
        userRepository = mock(UserRepository.class);
        jwtTokenService = mock(JwtTokenService.class);
        refreshTokenService = mock(RefreshTokenService.class);
        rateLimiter = mock(TwoFactorVerifyRateLimiter.class);
        AuthCookieService authCookieService = AuthCookieTestSupport.insecure();
        JwtProperties jwtProperties = new JwtProperties();
        jwtProperties.setAccessExpiry(Duration.ofMinutes(15));

        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders.standaloneSetup(new TwoFactorAuthController(
                        challengeService,
                        userRepository,
                        jwtTokenService,
                        refreshTokenService,
                        authCookieService,
                        jwtProperties,
                        rateLimiter))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    void validChallengeAndCodeReturnsSessionAndSetsRefreshCookie() throws Exception {
        UUID userId = UUID.randomUUID();
        User user = userWithRole(userId, Role.USER);
        when(challengeService.verifyAndConsume("valid-challenge", "123456")).thenReturn(userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(jwtTokenService.generateAccessTokenOnRefresh(user)).thenReturn("access-token");
        when(refreshTokenService.issueInitialRefreshToken(userId))
                .thenReturn(new RefreshTokenDto("refresh-token", Duration.ofDays(7)));

        mockMvc.perform(post("/api/auth/2fa/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "challengeId": "valid-challenge",
                                  "code": "123456"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId.toString()))
                .andExpect(jsonPath("$.accessToken").value("access-token"))
                .andExpect(jsonPath("$.authority").value("USER"))
                .andExpect(jsonPath("$.twoFactorRequired").value(false))
                .andExpect(cookie().value("refresh", "refresh-token"))
                .andExpect(cookie().httpOnly("refresh", true));

        verify(rateLimiter).checkAndRecord(anyString());
    }

    @Test
    void invalidCodeReturnsGenericUnauthorizedProblemDetailAndNoCookie() throws Exception {
        when(challengeService.verifyAndConsume("valid-challenge", "000000"))
                .thenThrow(TwoFactorChallengeException.invalidCode());

        mockMvc.perform(post("/api/auth/2fa/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "challengeId": "valid-challenge",
                                  "code": "000000"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Two-factor verification failed"))
                .andExpect(jsonPath("$.detail").value("Invalid or expired two-factor verification"))
                .andExpect(cookie().doesNotExist("refresh"));

        verify(refreshTokenService, never()).issueInitialRefreshToken(any());
    }

    @Test
    void expiredOrUnknownChallengeReturnsGenericUnauthorizedProblemDetail() throws Exception {
        when(challengeService.verifyAndConsume("stale-challenge", "123456"))
                .thenThrow(TwoFactorChallengeException.invalidChallenge());

        mockMvc.perform(post("/api/auth/2fa/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "challengeId": "stale-challenge",
                                  "code": "123456"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid or expired two-factor verification"))
                .andExpect(cookie().doesNotExist("refresh"));
    }

    @Test
    void rateLimitExceededReturnsTooManyRequestsBeforeConsultingTheChallenge() throws Exception {
        doThrow(new TwoFactorRateLimitExceededException()).when(rateLimiter).checkAndRecord(anyString());

        mockMvc.perform(post("/api/auth/2fa/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "challengeId": "any-challenge",
                                  "code": "123456"
                                }
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(cookie().doesNotExist("refresh"));

        verify(challengeService, never()).verifyAndConsume(anyString(), anyString());
    }

    @Test
    void blankRequestFieldsAreRejectedAsClientError() throws Exception {
        mockMvc.perform(post("/api/auth/2fa/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "challengeId": "",
                                  "code": ""
                                }
                                """))
                .andExpect(status().is4xxClientError());

        verify(challengeService, never()).verifyAndConsume(anyString(), anyString());
    }

    private static User userWithRole(UUID userId, Role role) {
        User user = new User();
        user.setId(userId);
        Authority authority = new Authority();
        authority.setRole(role);
        user.setAuthority(authority);
        return user;
    }
}
