package backend.repository;

import backend.entity.Review;
import backend.enums.ReviewModerationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigInteger;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReviewRepository extends JpaRepository<Review, BigInteger>, JpaSpecificationExecutor<Review> {

    boolean existsByUser_IdAndProduct_Id(UUID userId, BigInteger productId);

    /**
     * The caller's own review of one product, so a product page can prefill the comment
     * form instead of guessing whether the review sits on the currently loaded list page.
     */
    Optional<Review> findByUser_IdAndProduct_Id(UUID userId, BigInteger productId);

    /**
     * Reviews for one product. The entity graph loads the author so rendering a page of
     * reviews does not trigger one query per row.
     */
    @EntityGraph(attributePaths = "user")
    Page<Review> findByProduct_Id(BigInteger productId, Pageable pageable);

    @EntityGraph(attributePaths = "user")
    Page<Review> findByProduct_IdAndModerationStatus(
            BigInteger productId, ReviewModerationStatus moderationStatus, Pageable pageable);

    @Query("SELECT r.rating FROM Review r WHERE r.product.id = :productId AND r.moderationStatus = :status")
    List<Integer> findRatingsByProductIdAndModerationStatus(
            @Param("productId") BigInteger productId,
            @Param("status") ReviewModerationStatus status);

    /**
     * Increments the denormalized helpfulness counter without a read-modify-write cycle,
     * so concurrent voters cannot overwrite each other.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Review r SET r.helpfulCount = r.helpfulCount + 1 WHERE r.id = :reviewId")
    int incrementHelpfulCount(@Param("reviewId") BigInteger reviewId);

    /**
     * Decrements the counter with a floor of zero, so a stale unvote can never push it negative.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE Review r
            SET r.helpfulCount = CASE WHEN r.helpfulCount > 0 THEN r.helpfulCount - 1 ELSE 0 END
            WHERE r.id = :reviewId
            """)
    int decrementHelpfulCount(@Param("reviewId") BigInteger reviewId);

    @Query("SELECT r.product.id FROM Review r WHERE r.user.id = :userId AND r.product.id IN :productIds")
    List<BigInteger> findReviewedProductIds(
            @Param("userId") UUID userId,
            @Param("productIds") Collection<BigInteger> productIds);

    /**
     * Reads just the counter. Loading the whole {@code Review} would drag in the eagerly
     * mapped {@code User} graph, which is far too much work for confirming a vote.
     */
    @Query("SELECT r.helpfulCount FROM Review r WHERE r.id = :reviewId")
    Optional<Integer> findHelpfulCountById(@Param("reviewId") BigInteger reviewId);
}
