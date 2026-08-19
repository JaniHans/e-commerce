package backend.repository;

import backend.entity.Order;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigInteger;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, BigInteger> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") BigInteger id);

    @EntityGraph(attributePaths = {"orderItems", "orderItems.product", "payment", "customerDetails"})
    @Query("SELECT o FROM Order o WHERE o.id = :id")
    Optional<Order> findWithSettlementGraphById(@Param("id") BigInteger id);
}
