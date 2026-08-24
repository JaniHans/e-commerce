package backend.controller;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import backend.dto.checkout.ShippingAddressResponse;
import backend.dto.profile.ProfileResponse;
import backend.dto.profile.ProfileUpdateRequest;
import backend.exception.DuplicateException;
import backend.exception.GlobalExceptionHandler;
import backend.service.profile.ProfileService;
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
 * HTTP-level tests for GET/PUT /api/profile.
 * <p>
 * The acting user is the JWT subject, never a client-supplied id.
 * </p>
 */
class ProfileControllerTest {

    private ProfileService profileService;
    private MockMvc mockMvc;
    private UUID currentUserId;

    @BeforeEach
    void setUp() {
        profileService = mock(ProfileService.class);
        currentUserId = UUID.randomUUID();

        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .claim("sub", currentUserId.toString())
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));

        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders.standaloneSetup(new ProfileController(profileService))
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
    void getReturnsEmptyProfileForTheAuthenticatedUser() throws Exception {
        when(profileService.get(currentUserId)).thenReturn(emptyProfile());

        mockMvc.perform(get("/api/profile"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.email").value("shopper@example.test"))
                .andExpect(jsonPath("$.firstName").value(""))
                .andExpect(jsonPath("$.address.street").value(""))
                .andExpect(jsonPath("$.passwordChanged").value(false));
        verify(profileService).get(currentUserId);
    }

    @Test
    void putUpdatesTheAuthenticatedUserNotAClientSuppliedId() throws Exception {
        when(profileService.update(eq(currentUserId), org.mockito.ArgumentMatchers.any(ProfileUpdateRequest.class)))
                .thenReturn(filledProfile());

        mockMvc.perform(put("/api/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Ada"))
                .andExpect(jsonPath("$.address.postalCode").value("10117"));
        verify(profileService).update(eq(currentUserId), org.mockito.ArgumentMatchers.any(ProfileUpdateRequest.class));
    }

    @Test
    void putReturns400WhenValidationFails() throws Exception {
        mockMvc.perform(put("/api/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "not-an-email",
                                  "firstName": "",
                                  "lastName": "",
                                  "phone": "x",
                                  "address": {
                                    "street": "",
                                    "city": "",
                                    "postalCode": "",
                                    "country": "EST"
                                  }
                                }
                                """))
                .andExpect(status().isBadRequest());
        verify(profileService, never()).update(eq(currentUserId), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void putReturns409WhenEmailIsTaken() throws Exception {
        when(profileService.update(eq(currentUserId), org.mockito.ArgumentMatchers.any(ProfileUpdateRequest.class)))
                .thenThrow(new DuplicateException("Email already exists"));

        mockMvc.perform(put("/api/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Email already exists"));
    }

    @Test
    void getWithoutJwtIsUnauthorized() throws Exception {
        SecurityContextHolder.clearContext();

        mockMvc.perform(get("/api/profile"))
                .andExpect(status().isUnauthorized());
        verify(profileService, never()).get(org.mockito.ArgumentMatchers.any());
    }

    private static ProfileResponse emptyProfile() {
        return new ProfileResponse(
                "shopper@example.test",
                "",
                "",
                "",
                new ShippingAddressResponse("", "", "", "", ""),
                false);
    }

    private static ProfileResponse filledProfile() {
        return new ProfileResponse(
                "shopper@example.test",
                "Ada",
                "Lovelace",
                "+3725550000",
                new ShippingAddressResponse("Narva mnt 1", "Tallinn", "Harju", "10117", "EE"),
                false);
    }

    private static String validBody() {
        return """
                {
                  "email": "shopper@example.test",
                  "firstName": "Ada",
                  "lastName": "Lovelace",
                  "phone": "+3725550000",
                  "address": {
                    "street": "Narva mnt 1",
                    "city": "Tallinn",
                    "state": "Harju",
                    "postalCode": "10117",
                    "country": "EE"
                  }
                }
                """;
    }
}
