package backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import backend.dto.review.StaffCommentResponse;
import backend.exception.GlobalExceptionHandler;
import backend.exception.ResourceNotFoundException;
import backend.service.review.AdminStaffCommentService;
import java.math.BigInteger;
import java.time.Instant;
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

class AdminStaffCommentControllerTest {

    private static final UUID ADMIN_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final BigInteger PRODUCT_ID = BigInteger.valueOf(42);

    private AdminStaffCommentService staffCommentService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        staffCommentService = org.mockito.Mockito.mock(AdminStaffCommentService.class);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new AdminStaffCommentController(staffCommentService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();

        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .claim("sub", ADMIN_ID.toString())
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void commentOnProductCreatesStoreComment() throws Exception {
        when(staffCommentService.commentOnProduct(eq(ADMIN_ID), eq(PRODUCT_ID), any()))
                .thenReturn(new StaffCommentResponse(
                        "3", "42", null, "We restocked this", "Store",
                        Instant.parse("2026-08-31T10:00:00Z")));

        mockMvc.perform(post("/api/admin/products/42/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\":\"We restocked this\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.body").value("We restocked this"));
    }

    @Test
    void blankBodyReturns400() throws Exception {
        mockMvc.perform(post("/api/admin/products/42/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownProductIsNotFound() throws Exception {
        when(staffCommentService.commentOnProduct(eq(ADMIN_ID), eq(PRODUCT_ID), any()))
                .thenThrow(new ResourceNotFoundException("Product not found"));

        mockMvc.perform(post("/api/admin/products/42/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\":\"Hello\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteStaffCommentReturnsNoContent() throws Exception {
        mockMvc.perform(delete("/api/admin/staff-comments/3"))
                .andExpect(status().isNoContent());
        verify(staffCommentService).deleteComment(BigInteger.valueOf(3));
    }
}
