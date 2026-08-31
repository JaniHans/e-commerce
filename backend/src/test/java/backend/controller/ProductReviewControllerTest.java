package backend.controller;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import backend.dto.review.ProductReviewPageResponse;
import backend.dto.review.ReviewSummaryResponse;
import backend.exception.GlobalExceptionHandler;
import backend.exception.ResourceNotFoundException;
import backend.service.review.ReviewQueryService;
import java.math.BigInteger;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ProductReviewControllerTest {

    private static final BigInteger PRODUCT_ID = BigInteger.valueOf(42);

    private ReviewQueryService reviewQueryService;
    private MockMvc mockMvc;
    private UUID currentUserId;

    @BeforeEach
    void setUp() {
        reviewQueryService = Mockito.mock(ReviewQueryService.class);
        currentUserId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        mockMvc = MockMvcBuilders.standaloneSetup(new ProductReviewController(reviewQueryService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void anonymousReaderGetsTheListWithoutAToken() throws Exception {
        when(reviewQueryService.listReviews(eq(PRODUCT_ID), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(new ProductReviewPageResponse(List.of(sampleReview()), 0, 10, 1, 1, List.of()));

        mockMvc.perform(get("/api/products/42/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value("5"))
                .andExpect(jsonPath("$.content[0].helpfulCount").value(3))
                .andExpect(jsonPath("$.content[0].votedByCurrentUser").value(false))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void listNeverExposesTheAuthorEmail() throws Exception {
        when(reviewQueryService.listReviews(eq(PRODUCT_ID), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(new ProductReviewPageResponse(List.of(sampleReview()), 0, 10, 1, 1, List.of()));

        mockMvc.perform(get("/api/products/42/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].authorDisplayName").value("buyer"))
                .andExpect(jsonPath("$.content[0].email").doesNotExist());
    }

    @Test
    void sortAndPagingParametersAreForwarded() throws Exception {
        when(reviewQueryService.listReviews(eq(PRODUCT_ID), eq("newest"), eq(2), eq(5), isNull()))
                .thenReturn(new ProductReviewPageResponse(List.of(), 2, 5, 0, 0, List.of()));

        mockMvc.perform(get("/api/products/42/reviews")
                        .param("sort", "newest")
                        .param("page", "2")
                        .param("size", "5"))
                .andExpect(status().isOk());

        verify(reviewQueryService).listReviews(PRODUCT_ID, "newest", 2, 5, null);
    }

    @Test
    void signedInReaderIsIdentifiedToTheService() throws Exception {
        authenticate();
        when(reviewQueryService.listReviews(eq(PRODUCT_ID), isNull(), isNull(), isNull(), eq(currentUserId)))
                .thenReturn(new ProductReviewPageResponse(List.of(), 0, 10, 0, 0, List.of()));

        mockMvc.perform(get("/api/products/42/reviews"))
                .andExpect(status().isOk());

        verify(reviewQueryService).listReviews(PRODUCT_ID, null, null, null, currentUserId);
    }

    @Test
    void unsupportedSortIsRejectedAsBadRequest() throws Exception {
        when(reviewQueryService.listReviews(eq(PRODUCT_ID), eq("cheapest"), isNull(), isNull(), isNull()))
                .thenThrow(new IllegalArgumentException("Unsupported sort value: cheapest"));

        mockMvc.perform(get("/api/products/42/reviews").param("sort", "cheapest"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownProductIsNotFound() throws Exception {
        when(reviewQueryService.listReviews(eq(PRODUCT_ID), isNull(), isNull(), isNull(), isNull()))
                .thenThrow(new ResourceNotFoundException("Product not found"));

        mockMvc.perform(get("/api/products/42/reviews"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Product not found"));
    }

    private void authenticate() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .claim("sub", currentUserId.toString())
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    private static ReviewSummaryResponse sampleReview() {
        return new ReviewSummaryResponse(
                "5",
                PRODUCT_ID.toString(),
                5,
                "Solid build",
                Instant.parse("2026-08-01T10:00:00Z"),
                "buyer",
                3,
                false,
                List.of());
    }
}
