package backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import backend.dto.review.AdminReviewListResponse;
import backend.dto.review.AdminReviewResponse;
import backend.exception.GlobalExceptionHandler;
import backend.service.review.AdminReviewCommandService;
import backend.service.review.AdminReviewQueryService;
import java.math.BigInteger;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

class AdminReviewControllerTest {

    private AdminReviewQueryService queryService;
    private AdminReviewCommandService commandService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        queryService = org.mockito.Mockito.mock(AdminReviewQueryService.class);
        commandService = org.mockito.Mockito.mock(AdminReviewCommandService.class);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new AdminReviewController(queryService, commandService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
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

    private static final String UUID_USER = "11111111-1111-1111-1111-111111111111";
}
