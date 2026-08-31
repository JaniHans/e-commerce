package backend.repository;

import backend.entity.Order;
import backend.service.checkout.CheckoutOrderFactory;
import jakarta.persistence.LockModeType;
import jakarta.persistence.criteria.Expression;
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
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, BigInteger>,
        JpaSpecificationExecutor<Order>,
        OrderRepositoryCustom {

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

    @Query("""
            SELECT o.id FROM Order o
            WHERE o.status = :status AND o.createdAt < :cutoff
            ORDER BY o.createdAt ASC
            """)
    List<BigInteger> findIdsByStatusAndCreatedAtBefore(
            @Param("status") String status,
            @Param("cutoff") Instant cutoff,
            Pageable pageable);

    /**
     * Whether the account has an order in one of the given statuses containing the product.
     * Backs the review purchase check.
     */
    @Query("""
            SELECT COUNT(oi) > 0 FROM OrderItem oi
            WHERE oi.order.user.id = :userId
              AND oi.product.id = :productId
              AND oi.order.status IN :statuses
            """)
    boolean existsPurchasedProduct(
            @Param("userId") UUID userId,
            @Param("productId") BigInteger productId,
            @Param("statuses") Collection<String> statuses);

    /**
     * Batch form of {@link #existsPurchasedProduct}: the subset of the given products the
     * account has actually bought, resolved in one query instead of one per product.
     */
    @Query("""
            SELECT DISTINCT oi.product.id FROM OrderItem oi
            WHERE oi.order.user.id = :userId
              AND oi.product.id IN :productIds
              AND oi.order.status IN :statuses
            """)
    List<BigInteger> findPurchasedProductIds(
            @Param("userId") UUID userId,
            @Param("productIds") Collection<BigInteger> productIds,
            @Param("statuses") Collection<String> statuses);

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

    /**
     * Unprocessed ({@code pending}/{@code paid}) first, then newest {@code createdAt}.
     * Skips {@code orderBy} on count queries so pagination totals stay valid.
     */
    static Specification<Order> unprocessedFirst() {
        return (root, query, cb) -> {
            if (query != null && !isCountQuery(query.getResultType())) {
                Expression<Object> bucket = cb.selectCase()
                        .when(root.get("status").in(
                                CheckoutOrderFactory.ORDER_PENDING,
                                CheckoutOrderFactory.ORDER_PAID), 0)
                        .otherwise(1);
                query.orderBy(cb.asc(bucket), cb.desc(root.get("createdAt")));
            }
            return cb.conjunction();
        };
    }

    private static boolean isCountQuery(Class<?> resultType) {
        return resultType == Long.class || resultType == long.class;
    }
}
