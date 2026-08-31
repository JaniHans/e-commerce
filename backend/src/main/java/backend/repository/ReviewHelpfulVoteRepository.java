package backend.repository;

import backend.entity.ReviewHelpfulVote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigInteger;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ReviewHelpfulVoteRepository extends JpaRepository<ReviewHelpfulVote, BigInteger> {

    boolean existsByReview_IdAndVoterUser_Id(BigInteger reviewId, UUID voterUserId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM ReviewHelpfulVote v WHERE v.review.id = :reviewId AND v.voterUser.id = :voterUserId")
    int deleteByReviewIdAndVoterUserId(
            @Param("reviewId") BigInteger reviewId,
            @Param("voterUserId") UUID voterUserId);

    /**
     * Resolves "did I already vote" for a whole page of reviews in one query.
     */
    @Query("""
            SELECT v.review.id FROM ReviewHelpfulVote v
            WHERE v.voterUser.id = :voterUserId AND v.review.id IN :reviewIds
            """)
    List<BigInteger> findVotedReviewIds(
            @Param("voterUserId") UUID voterUserId,
            @Param("reviewIds") Collection<BigInteger> reviewIds);
}
