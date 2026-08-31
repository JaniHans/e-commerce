package backend.service.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.dto.review.ReviewHelpfulResponse;
import backend.entity.Review;
import backend.entity.ReviewHelpfulVote;
import backend.entity.User;
import backend.exception.ResourceNotFoundException;
import backend.repository.ReviewHelpfulVoteRepository;
import backend.repository.ReviewRepository;
import backend.repository.UserRepository;
import java.math.BigInteger;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class ReviewHelpfulServiceTest {

    private static final UUID VOTER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final BigInteger REVIEW_ID = BigInteger.valueOf(7);

    @Mock
    private ReviewRepository reviewRepository;
    @Mock
    private ReviewHelpfulVoteRepository helpfulVoteRepository;
    @Mock
    private UserRepository userRepository;

    private ReviewHelpfulService reviewHelpfulService;

    @BeforeEach
    void setUp() {
        reviewHelpfulService = new ReviewHelpfulService(reviewRepository, helpfulVoteRepository, userRepository);
    }

    @Test
    void firstVoteIncrementsTheCounter() {
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(review(3)));
        when(reviewRepository.findHelpfulCountById(REVIEW_ID)).thenReturn(Optional.of(4));
        when(helpfulVoteRepository.existsByReview_IdAndVoterUser_Id(REVIEW_ID, VOTER_ID)).thenReturn(false);
        when(userRepository.findById(VOTER_ID)).thenReturn(Optional.of(voter()));

        ReviewHelpfulResponse response = reviewHelpfulService.vote(VOTER_ID, REVIEW_ID);

        verify(reviewRepository).incrementHelpfulCount(REVIEW_ID);
        assertThat(response.helpfulCount()).isEqualTo(4);
        assertThat(response.voted()).isTrue();
    }

    @Test
    void secondVoteFromTheSameUserIsIdempotent() {
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(review(4)));
        when(helpfulVoteRepository.existsByReview_IdAndVoterUser_Id(REVIEW_ID, VOTER_ID)).thenReturn(true);

        ReviewHelpfulResponse response = reviewHelpfulService.vote(VOTER_ID, REVIEW_ID);

        verify(helpfulVoteRepository, never()).saveAndFlush(any(ReviewHelpfulVote.class));
        verify(reviewRepository, never()).incrementHelpfulCount(any());
        assertThat(response.helpfulCount()).isEqualTo(4);
        assertThat(response.voted()).isTrue();
    }

    @Test
    void concurrentDuplicateVoteDoesNotIncrementTwice() {
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(review(4)));
        when(reviewRepository.findHelpfulCountById(REVIEW_ID)).thenReturn(Optional.of(4));
        when(helpfulVoteRepository.existsByReview_IdAndVoterUser_Id(REVIEW_ID, VOTER_ID)).thenReturn(false);
        when(userRepository.findById(VOTER_ID)).thenReturn(Optional.of(voter()));
        when(helpfulVoteRepository.saveAndFlush(any(ReviewHelpfulVote.class)))
                .thenThrow(new DataIntegrityViolationException("uq_review_helpful_vote"));

        ReviewHelpfulResponse response = reviewHelpfulService.vote(VOTER_ID, REVIEW_ID);

        verify(reviewRepository, never()).incrementHelpfulCount(any());
        assertThat(response.helpfulCount()).isEqualTo(4);
        assertThat(response.voted()).isTrue();
    }

    @Test
    void unvoteDecrementsTheCounter() {
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(review(4)));
        when(reviewRepository.findHelpfulCountById(REVIEW_ID)).thenReturn(Optional.of(3));
        when(helpfulVoteRepository.deleteByReviewIdAndVoterUserId(REVIEW_ID, VOTER_ID)).thenReturn(1);

        ReviewHelpfulResponse response = reviewHelpfulService.removeVote(VOTER_ID, REVIEW_ID);

        verify(reviewRepository).decrementHelpfulCount(REVIEW_ID);
        assertThat(response.helpfulCount()).isEqualTo(3);
        assertThat(response.voted()).isFalse();
    }

    @Test
    void unvoteWithoutAnExistingVoteLeavesTheCounterAlone() {
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(review(0)));
        when(helpfulVoteRepository.deleteByReviewIdAndVoterUserId(REVIEW_ID, VOTER_ID)).thenReturn(0);

        ReviewHelpfulResponse response = reviewHelpfulService.removeVote(VOTER_ID, REVIEW_ID);

        verify(reviewRepository, never()).decrementHelpfulCount(any());
        assertThat(response.helpfulCount()).isZero();
        assertThat(response.voted()).isFalse();
    }

    @Test
    void votingOnAMissingReviewIsNotFound() {
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reviewHelpfulService.vote(VOTER_ID, REVIEW_ID))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private static Review review(int helpfulCount) {
        Review review = new Review();
        review.setId(REVIEW_ID);
        review.setHelpfulCount(helpfulCount);
        return review;
    }

    private static User voter() {
        User user = new User();
        user.setId(VOTER_ID);
        user.setUsername("voter");
        return user;
    }
}
