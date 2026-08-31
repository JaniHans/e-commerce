package backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import backend.dto.review.CreateReviewRequest;
import backend.dto.review.ReviewEligibilityListResponse;
import backend.dto.review.ReviewEligibilityResponse;
import backend.dto.review.ReviewHelpfulResponse;
import backend.dto.review.ReviewResponse;
import backend.dto.review.UpdateReviewCommentRequest;
import backend.exception.GlobalExceptionHandler;
import backend.exception.ResourceNotFoundException;
import backend.exception.ReviewNotPurchasedException;
import backend.service.review.ReviewEligibilityService;
import backend.service.review.ReviewHelpfulService;
import backend.service.review.ReviewService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigInteger;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ReviewControllerTest {

    private static final BigInteger REVIEW_ID = BigInteger.valueOf(7);

    private ReviewService reviewService;
    private ReviewHelpfulService reviewHelpfulService;
    private ReviewEligibilityService reviewEligibilityService;
    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private UUID currentUserId;

    @BeforeEach
    void setUp() {
        reviewService = Mockito.mock(ReviewService.class);
        reviewHelpfulService = Mockito.mock(ReviewHelpfulService.class);
        reviewEligibilityService = Mockito.mock(ReviewEligibilityService.class);
        objectMapper = new ObjectMapper();
        currentUserId = UUID.fromString("11111111-1111-1111-1111-111111111111");

        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .claim("sub", currentUserId.toString())
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));

        mockMvc = MockMvcBuilders.standaloneSetup(
                        new ReviewController(reviewService, reviewHelpfulService, reviewEligibilityService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createReturnsCreatedForABuyer() throws Exception {
        when(reviewService.createReview(eq(currentUserId), any(CreateReviewRequest.class)))
                .thenReturn(new ReviewResponse("1", "42", 5, "Solid", Instant.parse("2026-08-01T10:00:00Z")));

        mockMvc.perform(post("/api/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CreateReviewRequest("42", 5, "Solid"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("1"))
                .andExpect(jsonPath("$.rating").value(5));
    }

    @Test
    void createByANonBuyerIsForbiddenWithAProblemCode() throws Exception {
        when(reviewService.createReview(eq(currentUserId), any(CreateReviewRequest.class)))
                .thenThrow(new ReviewNotPurchasedException());

        mockMvc.perform(post("/api/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CreateReviewRequest("42", 5, "Never bought"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ReviewNotPurchasedException.CODE));
    }

    @Test
    void createWithARatingOutsideOneToFiveIsRejected() throws Exception {
        mockMvc.perform(post("/api/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CreateReviewRequest("42", 6, "Too high"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.rating").exists());

        verifyNoInteractions(reviewService);
    }

    @Test
    void createWithANonNumericProductIdIsRejected() throws Exception {
        mockMvc.perform(post("/api/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CreateReviewRequest("42; DROP TABLE review", 5, "Injection"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.productId").exists());

        verifyNoInteractions(reviewService);
    }

    @Test
    void updateCommentReturnsTheReviewWithItsRatingUnchanged() throws Exception {
        when(reviewService.updateComment(currentUserId, REVIEW_ID, "Held up well"))
                .thenReturn(new ReviewResponse("7", "42", 4, "Held up well", Instant.parse("2026-08-01T10:00:00Z")));

        mockMvc.perform(put("/api/reviews/7/comment")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UpdateReviewCommentRequest("Held up well"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.comment").value("Held up well"))
                .andExpect(jsonPath("$.rating").value(4));
    }

    @Test
    void updateCommentOnSomeoneElsesReviewIsNotFound() throws Exception {
        when(reviewService.updateComment(eq(currentUserId), eq(REVIEW_ID), any()))
                .thenThrow(new ResourceNotFoundException("Review not found"));

        mockMvc.perform(put("/api/reviews/7/comment")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UpdateReviewCommentRequest("Not mine"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateCommentLongerThanTheColumnIsRejected() throws Exception {
        mockMvc.perform(put("/api/reviews/7/comment")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UpdateReviewCommentRequest("x".repeat(256)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.comment").exists());

        verifyNoInteractions(reviewService);
    }

    @Test
    void myReviewReturnsTheCallersOwnRow() throws Exception {
        when(reviewService.findMyReview(currentUserId, BigInteger.valueOf(42)))
                .thenReturn(Optional.of(
                        new ReviewResponse("7", "42", 4, "Held up well", Instant.parse("2026-08-01T10:00:00Z"))));

        mockMvc.perform(get("/api/reviews/me").param("productId", "42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("7"))
                .andExpect(jsonPath("$.comment").value("Held up well"));
    }

    @Test
    void myReviewIsNoContentWhenTheAccountHasNotReviewed() throws Exception {
        when(reviewService.findMyReview(currentUserId, BigInteger.valueOf(42)))
                .thenReturn(Optional.empty());

        mockMvc.perform(get("/api/reviews/me").param("productId", "42"))
                .andExpect(status().isNoContent());
    }

    @Test
    void voteHelpfulReturnsTheUpdatedCounter() throws Exception {
        when(reviewHelpfulService.vote(currentUserId, REVIEW_ID))
                .thenReturn(new ReviewHelpfulResponse("7", 4, true));

        mockMvc.perform(post("/api/reviews/7/helpful"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.helpfulCount").value(4))
                .andExpect(jsonPath("$.voted").value(true));
    }

    @Test
    void removeHelpfulVoteReturnsTheUpdatedCounter() throws Exception {
        when(reviewHelpfulService.removeVote(currentUserId, REVIEW_ID))
                .thenReturn(new ReviewHelpfulResponse("7", 3, false));

        mockMvc.perform(delete("/api/reviews/7/helpful"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.helpfulCount").value(3))
                .andExpect(jsonPath("$.voted").value(false));
    }

    @Test
    void eligibilityAcceptsACommaSeparatedBatch() throws Exception {
        when(reviewEligibilityService.resolve(
                currentUserId, List.of(BigInteger.ONE, BigInteger.TWO)))
                .thenReturn(new ReviewEligibilityListResponse(List.of(
                        new ReviewEligibilityResponse("1", true, ReviewEligibilityResponse.ELIGIBLE),
                        new ReviewEligibilityResponse("2", false, ReviewEligibilityResponse.NOT_PURCHASED))));

        mockMvc.perform(get("/api/reviews/eligibility").param("productIds", "1,2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].canReview").value(true))
                .andExpect(jsonPath("$.items[1].reason").value("NOT_PURCHASED"));

        verify(reviewEligibilityService).resolve(currentUserId, List.of(BigInteger.ONE, BigInteger.TWO));
    }

    @Test
    void oversizedEligibilityBatchIsRejected() throws Exception {
        when(reviewEligibilityService.resolve(eq(currentUserId), any()))
                .thenThrow(new IllegalArgumentException("At most 50 product ids per request"));

        mockMvc.perform(get("/api/reviews/eligibility").param("productIds", "1,2,3"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void writesWithoutAJwtAreUnauthorized() throws Exception {
        SecurityContextHolder.clearContext();

        mockMvc.perform(post("/api/reviews/7/helpful"))
                .andExpect(status().isUnauthorized());
    }
}
