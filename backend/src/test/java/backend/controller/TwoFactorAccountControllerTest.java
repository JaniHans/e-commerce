package backend.controller;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import backend.dto.twofactor.TotpSetupResponse;
import backend.exception.GlobalExceptionHandler;
import backend.exception.TwoFactorException;
import backend.service.twofactor.TwoFactorEnrollmentService;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

/**
 * HTTP-level tests for authenticated TOTP enrollment/management endpoints.
 * <p>
 * The acting user is always resolved from the validated app JWT subject (simulated here via
 * a {@link JwtAuthenticationToken} in the security context), never from a client-supplied
 * body/path value, matching the invariant documented on {@link TwoFactorAccountController}.
 * </p>
 */
class TwoFactorAccountControllerTest {

    private TwoFactorEnrollmentService enrollmentService;
    private MockMvc mockMvc;
    private UUID currentUserId;

    @BeforeEach
    void setUp() {
        enrollmentService = mock(TwoFactorEnrollmentService.class);
        currentUserId = UUID.randomUUID();

        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .claim("sub", currentUserId.toString())
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));

        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders.standaloneSetup(new TwoFactorAccountController(enrollmentService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void statusReflectsTheAuthenticatedUserNotAClientSuppliedId() throws Exception {
        when(enrollmentService.isEnabled(currentUserId)).thenReturn(true);

        mockMvc.perform(get("/api/account/2fa/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true));
    }

    @Test
    void setupReturnsProvisioningData() throws Exception {
        when(enrollmentService.setupTotp(currentUserId))
                .thenReturn(new TotpSetupResponse("SECRET", "otpauth://totp/x", "NaturalMente Amati"));

        mockMvc.perform(post("/api/account/2fa/totp/setup"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.secret").value("SECRET"))
                .andExpect(jsonPath("$.otpauthUri").value("otpauth://totp/x"));
    }

    @Test
    void confirmReturnsRecoveryCodesOnValidCode() throws Exception {
        when(enrollmentService.confirmTotp(currentUserId, "123456")).thenReturn(List.of("A1B2C-D3E4F"));

        mockMvc.perform(post("/api/account/2fa/totp/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "code": "123456" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recoveryCodes[0]").value("A1B2C-D3E4F"));
    }

    @Test
    void confirmWithInvalidCodeReturnsBadRequestProblemDetail() throws Exception {
        when(enrollmentService.confirmTotp(eq(currentUserId), eq("000000")))
                .thenThrow(TwoFactorException.invalidCode());

        mockMvc.perform(post("/api/account/2fa/totp/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "code": "000000" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Two-factor authentication failed"));
    }

    @Test
    void disableReturnsNoContentOnValidCode() throws Exception {
        mockMvc.perform(post("/api/account/2fa/totp/disable")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "code": "123456" }
                                """))
                .andExpect(status().isNoContent());
    }

    @Test
    void disableWithInvalidCodeReturnsBadRequestProblemDetail() throws Exception {
        org.mockito.Mockito.doThrow(TwoFactorException.invalidCode())
                .when(enrollmentService).disableTotp(currentUserId, "000000");

        mockMvc.perform(post("/api/account/2fa/totp/disable")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "code": "000000" }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void regenerateRecoveryCodesReturnsFreshCodesOnValidCode() throws Exception {
        when(enrollmentService.regenerateRecoveryCodes(currentUserId, "123456"))
                .thenReturn(List.of("NEW01-CODEA", "NEW02-CODEB"));

        mockMvc.perform(post("/api/account/2fa/recovery-codes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "code": "123456" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recoveryCodes.length()").value(2))
                .andExpect(jsonPath("$.recoveryCodes[0]").value("NEW01-CODEA"));
    }

    @Test
    void regenerateRecoveryCodesWithInvalidCodeReturnsBadRequestProblemDetail() throws Exception {
        when(enrollmentService.regenerateRecoveryCodes(eq(currentUserId), eq("000000")))
                .thenThrow(TwoFactorException.invalidCode());

        mockMvc.perform(post("/api/account/2fa/recovery-codes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "code": "000000" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Two-factor authentication failed"));
    }
}
