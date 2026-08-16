package backend.repository;

import backend.entity.CartItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.math.BigInteger;
import java.util.Optional;

public interface CartItemRepository extends JpaRepository<CartItem, BigInteger> {

    Optional<CartItem> findByIdAndCart_Id(BigInteger id, BigInteger cartId);

    Optional<CartItem> findByCart_IdAndProduct_Id(BigInteger cartId, BigInteger productId);
}
