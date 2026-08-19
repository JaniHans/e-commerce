package backend.repository;

import backend.entity.Order;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigInteger;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, BigInteger> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") BigInteger id);

    @EntityGraph(attributePaths = {"orderItems", "orderItems.product", "payment", "customerDetails", "user"})
    @Query("SELECT o FROM Order o WHERE o.id = :id")
    Optional<Order> findWithSettlementGraphById(@Param("id") BigInteger id);

    @EntityGraph(attributePaths = {"orderItems", "orderItems.product", "payment", "shippingAddress", "user"})
    @Query("SELECT o FROM Order o WHERE o.id = :id")
    Optional<Order> findWithDetailGraphById(@Param("id") BigInteger id);

    @EntityGraph(attributePaths = {"orderItems", "orderItems.product", "payment", "shippingAddress", "user"})
    Page<Order> findByUser_Id(UUID userId, Pageable pageable);

    @EntityGraph(attributePaths = {"orderItems", "orderItems.product", "payment", "shippingAddress", "user"})
    Page<Order> findByUser_IdAndStatus(UUID userId, String status, Pageable pageable);

    @Query("""
            SELECT o.id FROM Order o
            WHERE o.status = :status AND o.createdAt < :cutoff
            ORDER BY o.createdAt ASC
            """)
    List<BigInteger> findIdsByStatusAndCreatedAtBefore(
            @Param("status") String status,
            @Param("cutoff") Instant cutoff,
            Pageable pageable);
}
