package backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import backend.dto.review.AdminReviewListResponse;
import backend.dto.review.AdminReviewResponse;
import backend.dto.review.StaffCommentResponse;
import backend.exception.GlobalExceptionHandler;
import backend.service.review.AdminReviewCommandService;
import backend.service.review.AdminReviewQueryService;
import backend.service.review.AdminStaffCommentService;
import java.math.BigInteger;
import java.time.Instant;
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

class AdminReviewControllerTest {

    private static final String UUID_USER = "11111111-1111-1111-1111-111111111111";
    private static final UUID ADMIN_ID = UUID.fromString(UUID_USER);

    private AdminReviewQueryService queryService;
    private AdminReviewCommandService commandService;
    private AdminStaffCommentService staffCommentService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        queryService = org.mockito.Mockito.mock(AdminReviewQueryService.class);
        commandService = org.mockito.Mockito.mock(AdminReviewCommandService.class);
        staffCommentService = org.mockito.Mockito.mock(AdminStaffCommentService.class);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new AdminReviewController(queryService, commandService, staffCommentService))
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
    void listReturnsPendingQueue() throws Exception {
        when(queryService.list("pending", 0, 20)).thenReturn(new AdminReviewListResponse(
                List.of(new AdminReviewResponse(
                        "7", "42", 5, "Nice", Instant.parse("2026-08-01T10:00:00Z"),
                        "pending", UUID_USER, "buyer@example.test")),
                0, 20, 1, 1));

        mockMvc.perform(get("/api/admin/reviews").param("status", "pending"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].moderationStatus").value("pending"));
    }

    @Test
    void patchApprovesReview() throws Exception {
        when(commandService.patch(eq(BigInteger.valueOf(7)), any())).thenReturn(new AdminReviewResponse(
                "7", "42", 5, "Nice", Instant.parse("2026-08-01T10:00:00Z"),
                "approved", UUID_USER, "buyer@example.test"));

        mockMvc.perform(patch("/api/admin/reviews/7")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moderationStatus\":\"approved\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.moderationStatus").value("approved"));
    }

    @Test
    void blankStatusReturns400() throws Exception {
        mockMvc.perform(patch("/api/admin/reviews/7")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moderationStatus\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void replyCreatesStoreReply() throws Exception {
        authenticate();
        when(staffCommentService.replyToReview(eq(ADMIN_ID), eq(BigInteger.valueOf(7)), any()))
                .thenReturn(new StaffCommentResponse(
                        "9", "42", "7", "Thanks for buying", "Store",
                        Instant.parse("2026-08-31T10:00:00Z")));

        mockMvc.perform(post("/api/admin/reviews/7/replies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\":\"Thanks for buying\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.body").value("Thanks for buying"))
                .andExpect(jsonPath("$.authorDisplayName").value("Store"));
    }

    @Test
    void blankReplyBodyReturns400() throws Exception {
        authenticate();
        mockMvc.perform(post("/api/admin/reviews/7/replies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deleteRemovesReview() throws Exception {
        mockMvc.perform(delete("/api/admin/reviews/7"))
                .andExpect(status().isNoContent());
        verify(commandService).delete(BigInteger.valueOf(7));
    }

    private void authenticate() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .claim("sub", UUID_USER)
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }
}
