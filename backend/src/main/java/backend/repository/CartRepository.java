package backend.repository;

import backend.entity.Cart;
import org.springframework.data.jpa.repository.JpaRepository;

import java.math.BigInteger;
import java.util.Optional;
import java.util.UUID;

public interface CartRepository extends JpaRepository<Cart, BigInteger> {

    Optional<Cart> findByUser_Id(UUID userId);

    Optional<Cart> findByGuestToken(UUID guestToken);
}
