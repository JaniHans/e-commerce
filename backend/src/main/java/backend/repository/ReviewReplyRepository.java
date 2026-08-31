package backend.repository;

import backend.entity.ReviewReply;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.math.BigInteger;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ReviewReplyRepository extends JpaRepository<ReviewReply, BigInteger> {

    Optional<ReviewReply> findByIdAndDeletedAtIsNull(BigInteger id);

    @EntityGraph(attributePaths = {"author", "review", "product"})
    List<ReviewReply> findByReview_IdInAndDeletedAtIsNullOrderByCreatedAtAsc(Collection<BigInteger> reviewIds);

    @EntityGraph(attributePaths = {"author", "product"})
    List<ReviewReply> findByProduct_IdAndReviewIsNullAndDeletedAtIsNullOrderByCreatedAtAsc(BigInteger productId);
}
