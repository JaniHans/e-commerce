package backend.service.review;

import backend.dto.review.ReviewHelpfulResponse;
import backend.entity.Review;
import backend.entity.ReviewHelpfulVote;
import backend.entity.User;
import backend.exception.ResourceNotFoundException;
import backend.repository.ReviewHelpfulVoteRepository;
import backend.repository.ReviewRepository;
import backend.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

/**
 * Casts and withdraws review helpfulness votes.
 * <p>
 * The vote row and the {@code review.helpful_count} update happen in one transaction.
 * The counter is denormalised for sorting; {@code review_helpful_vote} stays the authority
 * on who voted, so the counter can always be rebuilt from it.
 * </p>
 */
@Service
public class ReviewHelpfulService {

    private final ReviewRepository reviewRepository;
    private final ReviewHelpfulVoteRepository helpfulVoteRepository;
    private final UserRepository userRepository;

    public ReviewHelpfulService(
            ReviewRepository reviewRepository,
            ReviewHelpfulVoteRepository helpfulVoteRepository,
            UserRepository userRepository) {
        this.reviewRepository = reviewRepository;
        this.helpfulVoteRepository = helpfulVoteRepository;
        this.userRepository = userRepository;
    }

    /**
     * Records that the user found the review helpful.
     * <p>
     * Idempotent: voting twice leaves the counter untouched and reports the current value,
     * so a double-clicked button cannot inflate the ranking.
     * </p>
     *
     * @param userId   authenticated voter
     * @param reviewId review being voted on
     * @return the counter after the operation
     * @throws ResourceNotFoundException when the review or user does not exist
     */
    @Transactional
    public ReviewHelpfulResponse vote(UUID userId, BigInteger reviewId) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found"));

        if (helpfulVoteRepository.existsByReview_IdAndVoterUser_Id(reviewId, userId)) {
            return voted(reviewId, review.getHelpfulCount(), true);
        }

        User voter = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        ReviewHelpfulVote vote = new ReviewHelpfulVote();
        vote.setReview(review);
        vote.setVoterUser(voter);
        vote.setCreatedAt(Timestamp.from(Instant.now()));

        try {
            helpfulVoteRepository.saveAndFlush(vote);
        } catch (DataIntegrityViolationException concurrentDuplicate) {
            // Two simultaneous requests from the same account; the unique constraint picked a winner.
            return voted(reviewId, currentCount(reviewId), true);
        }

        reviewRepository.incrementHelpfulCount(reviewId);
        return voted(reviewId, currentCount(reviewId), true);
    }

    /**
     * Withdraws a previous vote. Withdrawing a vote that was never cast is a no-op.
     *
     * @param userId   authenticated voter
     * @param reviewId review being unvoted
     * @return the counter after the operation
     * @throws ResourceNotFoundException when the review does not exist
     */
    @Transactional
    public ReviewHelpfulResponse removeVote(UUID userId, BigInteger reviewId) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found"));

        int removed = helpfulVoteRepository.deleteByReviewIdAndVoterUserId(reviewId, userId);
        if (removed == 0) {
            return voted(reviewId, review.getHelpfulCount(), false);
        }

        reviewRepository.decrementHelpfulCount(reviewId);
        return voted(reviewId, currentCount(reviewId), false);
    }

    /**
     * Re-reads the counter after a bulk update, which writes past the persistence context.
     */
    private int currentCount(BigInteger reviewId) {
        return reviewRepository.findHelpfulCountById(reviewId).orElse(0);
    }

    private static ReviewHelpfulResponse voted(BigInteger reviewId, int helpfulCount, boolean voted) {
        return new ReviewHelpfulResponse(reviewId.toString(), helpfulCount, voted);
    }
}
