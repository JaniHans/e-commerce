package backend.repository;

import backend.entity.Cart;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigInteger;
import java.util.Optional;
import java.util.UUID;

public interface CartRepository extends JpaRepository<Cart, BigInteger> {

    Optional<Cart> findByUser_Id(UUID userId);

    Optional<Cart> findByGuestToken(UUID guestToken);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Cart c WHERE c.id = :id")
    Optional<Cart> findByIdForUpdate(@Param("id") BigInteger id);
}
