package backend.service.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import backend.config.ReviewProperties;
import backend.dto.review.ReviewEligibilityListResponse;
import backend.dto.review.ReviewEligibilityResponse;
import backend.repository.ReviewRepository;
import java.math.BigInteger;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReviewEligibilityServiceTest {

    private static final UUID USER_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");
    private static final BigInteger BOUGHT = BigInteger.ONE;
    private static final BigInteger BOUGHT_AND_REVIEWED = BigInteger.TWO;
    private static final BigInteger NOT_BOUGHT = BigInteger.valueOf(3);

    @Mock
    private ReviewPurchaseVerifier purchaseVerifier;
    @Mock
    private ReviewRepository reviewRepository;

    private ReviewEligibilityService reviewEligibilityService;

    @BeforeEach
    void setUp() {
        ReviewProperties properties = new ReviewProperties();
        properties.setDefaultPageSize(10);
        properties.setMaxPageSize(50);
        properties.setMaxEligibilityBatchSize(50);
        reviewEligibilityService = new ReviewEligibilityService(purchaseVerifier, reviewRepository, properties);
    }

    @Test
    void classifiesEachProductAndPreservesRequestOrder() {
        when(purchaseVerifier.purchasedProductIds(eq(USER_ID), any()))
                .thenReturn(Set.of(BOUGHT, BOUGHT_AND_REVIEWED));
        when(reviewRepository.findReviewedProductIds(eq(USER_ID), any()))
                .thenReturn(List.of(BOUGHT_AND_REVIEWED));

        ReviewEligibilityListResponse response = reviewEligibilityService.resolve(
                USER_ID, List.of(NOT_BOUGHT, BOUGHT, BOUGHT_AND_REVIEWED));

        assertThat(response.items())
                .extracting(ReviewEligibilityResponse::productId, ReviewEligibilityResponse::reason)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("3", ReviewEligibilityResponse.NOT_PURCHASED),
                        org.assertj.core.groups.Tuple.tuple("1", ReviewEligibilityResponse.ELIGIBLE),
                        org.assertj.core.groups.Tuple.tuple("2", ReviewEligibilityResponse.ALREADY_REVIEWED));
        assertThat(response.items())
                .extracting(ReviewEligibilityResponse::canReview)
                .containsExactly(false, true, false);
    }

    @Test
    void duplicateProductIdsCollapseToOneEntry() {
        when(purchaseVerifier.purchasedProductIds(eq(USER_ID), any())).thenReturn(Set.of(BOUGHT));
        when(reviewRepository.findReviewedProductIds(eq(USER_ID), any())).thenReturn(List.of());

        ReviewEligibilityListResponse response = reviewEligibilityService.resolve(
                USER_ID, List.of(BOUGHT, BOUGHT, BOUGHT));

        assertThat(response.items()).hasSize(1);
    }

    @Test
    void emptyRequestSkipsTheQueriesEntirely() {
        ReviewEligibilityListResponse response = reviewEligibilityService.resolve(USER_ID, List.of());

        assertThat(response.items()).isEmpty();
        verifyNoInteractions(purchaseVerifier, reviewRepository);
    }

    @Test
    void oversizedBatchIsRejected() {
        List<BigInteger> tooMany = IntStream.rangeClosed(1, 51)
                .mapToObj(BigInteger::valueOf)
                .toList();

        assertThatThrownBy(() -> reviewEligibilityService.resolve(USER_ID, tooMany))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("50");

        verifyNoInteractions(purchaseVerifier, reviewRepository);
    }
}
