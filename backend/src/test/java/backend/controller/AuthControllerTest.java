package backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import backend.config.JwtProperties;
import backend.dto.login.user.LoginResponse;
import backend.dto.login.user.RefreshTokenDto;
import backend.dto.login.user.RefreshTokenRotationDto;
import backend.dto.login.user.SignUpResponse;
import backend.exception.CaptchaVerificationException;
import backend.exception.DuplicateException;
import backend.exception.GlobalExceptionHandler;
import backend.exception.PasswordResetException;
import backend.exception.RefreshTokenExpiredException;
import backend.service.AuthCookieService;
import backend.service.AuthCookieTestSupport;
import backend.service.AuthService;
import backend.service.PasswordRecoveryService;
import backend.service.RefreshTokenService;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

class AuthControllerTest {

    private AuthService authService;
    private RefreshTokenService refreshTokenService;
    private PasswordRecoveryService passwordRecoveryService;
    private MockMvc mockMvc;
    private MockMvc mockMvc1;

    @BeforeEach
    void setUp() {
        authService = org.mockito.Mockito.mock(AuthService.class);
        refreshTokenService = org.mockito.Mockito.mock(RefreshTokenService.class);
        passwordRecoveryService = org.mockito.Mockito.mock(PasswordRecoveryService.class);
        JwtProperties jwtProperties = new JwtProperties();
        AuthCookieService authCookieService = AuthCookieTestSupport.insecure();
        jwtProperties.setAccessExpiry(Duration.ofMinutes(15));

        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc1 = MockMvcBuilders.standaloneSetup(new PasswordRecoveryController(
                        passwordRecoveryService
                ))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();

        mockMvc = MockMvcBuilders.standaloneSetup(new AuthController(
                        authService,
                        refreshTokenService,
                        jwtProperties,
                        authCookieService
                ))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    void registerReturnsCreatedResponseShapeAndLocation() throws Exception {
        UUID userId = UUID.randomUUID();
        when(authService.register(any(), any())).thenReturn(new SignUpResponse(
                userId.toString(),
                "shopper@example.test",
                Instant.parse("2026-05-25T10:00:00Z"),
                true,
                "Account registered",
                "guest"
        ));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "shopper@example.test",
                                  "password": "ValidPassword123!"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/users/" + userId))
                .andExpect(jsonPath("$.id").value(userId.toString()))
                .andExpect(jsonPath("$.email").value("shopper@example.test"))
                .andExpect(jsonPath("$.created").value(true))
                .andExpect(jsonPath("$.message").value("Account registered"))
                .andExpect(jsonPath("$.authority").value("guest"));
    }

    @Test
    void duplicateRegistrationReturnsConflictProblemDetail() throws Exception {
        when(authService.register(any(), any())).thenThrow(new DuplicateException("Email already exists"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "shopper@example.test",
                                  "password": "ValidPassword123!"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Email already exists"));
    }

    @Test
    void invalidCaptchaReturnsGenericProblemDetail() throws Exception {
        when(authService.register(any(), any())).thenThrow(new CaptchaVerificationException());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "shopper@example.test",
                                  "password": "ValidPassword123!",
                                  "captchaToken": "bad-token"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("CAPTCHA verification failed"))
                .andExpect(jsonPath("$.detail").value("Could not verify this request."));
    }

    @Test
    void invalidRegistrationPayloadReturnsClientError() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "bad",
                                  "password": ""
                                }
                                """))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void forgotPasswordReturnsGenericSuccessResponse() throws Exception {
        when(passwordRecoveryService.requestReset(any(), nullable(String.class), any()))
                .thenReturn(PasswordRecoveryService.FORGOT_PASSWORD_MESSAGE);

        mockMvc1.perform(post("/api/auth/password/forgot")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "shopper@example.test"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value(PasswordRecoveryService.FORGOT_PASSWORD_MESSAGE));
    }

    @Test
    void resetPasswordReturnsSuccessResponse() throws Exception {
        when(passwordRecoveryService.resetPassword(any(), any()))
                .thenReturn(PasswordRecoveryService.RESET_PASSWORD_MESSAGE);

        mockMvc1.perform(post("/api/auth/password/reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "token": "transport-token",
                                  "newPassword": "NewPassword123!"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value(PasswordRecoveryService.RESET_PASSWORD_MESSAGE));
    }

    @Test
    void resetPasswordInvalidTokenReturnsGenericProblemDetail() throws Exception {
        when(passwordRecoveryService.resetPassword(any(), any()))
                .thenThrow(PasswordResetException.invalidOrExpired());

        mockMvc1.perform(post("/api/auth/password/reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "token": "invalid-token",
                                  "newPassword": "NewPassword123!"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Password reset link is invalid or expired"));
    }

    @Test
    void loginReturnsAccessTokenAndRefreshCookie() throws Exception {
        UUID userId = UUID.randomUUID();
        when(authService.login(any())).thenReturn(new LoginResponse(
                userId.toString(),
                "access-token",
                "Bearer",
                Duration.ofMinutes(15).getSeconds(),
                "You are logged in",
                true,
                "USER",
                false,
                null,
                false,
                "Ada"
        ));
        when(refreshTokenService.issueInitialRefreshToken(userId))
                .thenReturn(new RefreshTokenDto("refresh-token", Duration.ofDays(7)));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userNameOrEmail": "shopper@example.test",
                                  "password": "ValidPassword123!"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId.toString()))
                .andExpect(jsonPath("$.accessToken").value("access-token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.authority").value("USER"))
                .andExpect(jsonPath("$.firstName").value("Ada"))
                .andExpect(cookie().value("refresh", "refresh-token"))
                .andExpect(cookie().httpOnly("refresh", true));
    }

    @Test
    void adminEnrolmentLoginDoesNotIssueRefreshCookie() throws Exception {
        UUID userId = UUID.randomUUID();
        when(authService.login(any())).thenReturn(new LoginResponse(
                userId.toString(),
                "enrolment-token",
                "Bearer",
                Duration.ofMinutes(15).getSeconds(),
                "Admin two-factor enrollment required",
                true,
                "ADMIN",
                false,
                null,
                true,
                "Ada"
        ));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userNameOrEmail": "admin@example.test",
                                  "password": "ValidPassword123!"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.adminTwoFactorEnrollmentRequired").value(true))
                .andExpect(jsonPath("$.accessToken").value("enrolment-token"))
                .andExpect(cookie().doesNotExist("refresh"));
    }

    @Test
    void loginMalformedJsonReturnsBadRequestProblemDetail() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{email:broken}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Malformed request body"))
                .andExpect(jsonPath("$.detail").value("Malformed request body"));
    }

    @Test
    void loginAuthenticationFailureReturnsUnauthorizedProblemDetail() throws Exception {
        when(authService.login(any())).thenThrow(new BadCredentialsException("bad credentials"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userNameOrEmail": "shopper@example.test",
                                  "password": "wrong-password"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid credentials"));
    }

    @Test
    void refreshWithoutCookieReturnsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/auth/refresh"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshWithInvalidCookieReturnsUnauthorizedProblemDetail() throws Exception {
        when(refreshTokenService.rotateRefreshToken("invalid-refresh"))
                .thenThrow(new BadCredentialsException("bad token"));

        mockMvc.perform(post("/api/auth/refresh")
                        .cookie(new jakarta.servlet.http.Cookie("refresh", "invalid-refresh")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid credentials"));
    }

    @Test
    void refreshWithExpiredCookieReturnsUnauthorizedProblemDetail() throws Exception {
        when(refreshTokenService.rotateRefreshToken("expired-refresh"))
                .thenThrow(new RefreshTokenExpiredException("Token expired"));

        mockMvc.perform(post("/api/auth/refresh")
                        .cookie(new jakarta.servlet.http.Cookie("refresh", "expired-refresh")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Token expired"));
    }

    @Test
    void refreshWithValidCookieReturnsNewAccessTokenAndHttpOnlyCookie() throws Exception {
        when(refreshTokenService.rotateRefreshToken("valid-refresh"))
                .thenReturn(new RefreshTokenRotationDto("rotated-refresh", Duration.ofDays(7), "new-access-token", "Ada"));

        mockMvc.perform(post("/api/auth/refresh")
                        .cookie(new jakarta.servlet.http.Cookie("refresh", "valid-refresh")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("new-access-token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(Duration.ofMinutes(15).getSeconds()))
                .andExpect(jsonPath("$.firstName").value("Ada"))
                .andExpect(cookie().value("refresh", "rotated-refresh"))
                .andExpect(cookie().httpOnly("refresh", true));
    }
}
