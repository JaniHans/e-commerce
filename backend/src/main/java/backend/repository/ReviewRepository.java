package backend.repository;

import backend.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;

import java.math.BigInteger;
import java.util.UUID;

public interface ReviewRepository extends JpaRepository<Review, BigInteger> {

    boolean existsByUser_IdAndProduct_Id(UUID userId, BigInteger productId);
}
