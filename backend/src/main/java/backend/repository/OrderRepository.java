package backend.repository;

import backend.entity.Order;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigInteger;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, BigInteger>, JpaSpecificationExecutor<Order> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") BigInteger id);

    @EntityGraph(attributePaths = {"orderItems", "orderItems.product", "payment", "customerDetails", "user"})
    @Query("SELECT o FROM Order o WHERE o.id = :id")
    Optional<Order> findWithSettlementGraphById(@Param("id") BigInteger id);

    @EntityGraph(attributePaths = {
            "orderItems", "orderItems.product", "payment", "shippingAddress", "user", "customerDetails"
    })
    @Query("SELECT o FROM Order o WHERE o.id = :id")
    Optional<Order> findWithDetailGraphById(@Param("id") BigInteger id);

    @EntityGraph(attributePaths = {"orderItems", "orderItems.product", "payment", "shippingAddress", "user"})
    Page<Order> findAll(Specification<Order> spec, Pageable pageable);

    @EntityGraph(attributePaths = {
            "orderItems", "orderItems.product", "payment", "shippingAddress", "user", "customerDetails"
    })
    @Query(
            value = """
                    SELECT o FROM Order o
                    WHERE (:status IS NULL OR o.status = :status)
                      AND (:fromInstant IS NULL OR o.createdAt >= :fromInstant)
                      AND (:toInstant IS NULL OR o.createdAt <= :toInstant)
                    ORDER BY CASE WHEN o.status IN ('pending', 'paid') THEN 0 ELSE 1 END ASC, o.createdAt DESC
                    """,
            countQuery = """
                    SELECT COUNT(o) FROM Order o
                    WHERE (:status IS NULL OR o.status = :status)
                      AND (:fromInstant IS NULL OR o.createdAt >= :fromInstant)
                      AND (:toInstant IS NULL OR o.createdAt <= :toInstant)
                    """)
    Page<Order> findAdminFiltered(
            @Param("status") String status,
            @Param("fromInstant") Instant fromInstant,
            @Param("toInstant") Instant toInstant,
            Pageable pageable);

    @Query("""
            SELECT o.id FROM Order o
            WHERE o.status = :status AND o.createdAt < :cutoff
            ORDER BY o.createdAt ASC
            """)
    List<BigInteger> findIdsByStatusAndCreatedAtBefore(
            @Param("status") String status,
            @Param("cutoff") Instant cutoff,
            Pageable pageable);

    static Specification<Order> ownedBy(UUID userId) {
        return (root, query, cb) -> cb.equal(root.get("user").get("id"), userId);
    }

    static Specification<Order> hasStatus(String status) {
        return (root, query, cb) -> status == null ? cb.conjunction() : cb.equal(root.get("status"), status);
    }

    static Specification<Order> createdFrom(Instant from) {
        return (root, query, cb) -> from == null
                ? cb.conjunction()
                : cb.greaterThanOrEqualTo(root.get("createdAt"), from);
    }

    static Specification<Order> createdTo(Instant to) {
        return (root, query, cb) -> to == null
                ? cb.conjunction()
                : cb.lessThanOrEqualTo(root.get("createdAt"), to);
    }
}
