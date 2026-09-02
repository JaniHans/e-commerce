package backend.repository;

import backend.entity.Product;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigInteger;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, BigInteger>, JpaSpecificationExecutor<Product> {

    boolean existsByDeletedAtIsNull();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Product p WHERE p.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") BigInteger id);

    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE Product p
            SET p.stockQuantity = p.stockQuantity - :qty
            WHERE p.id = :id AND p.stockQuantity >= :qty
            """)
    int decrementIfAvailable(@Param("id") BigInteger id, @Param("qty") long qty);

    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE Product p
            SET p.stockQuantity = p.stockQuantity + :qty
            WHERE p.id = :id
            """)
    int incrementStock(@Param("id") BigInteger id, @Param("qty") long qty);

    @Query("""
            SELECT DISTINCT p FROM Product p
            JOIN FETCH p.category
            WHERE p.deletedAt IS NULL
              AND p.stockQuantity > 0
              AND p.category.id IN :categoryIds
              AND p.id NOT IN :excludeIds
            ORDER BY p.ratingAvg DESC, p.id DESC
            """)
    List<Product> findRecommended(
            @Param("categoryIds") Collection<Long> categoryIds,
            @Param("excludeIds") Collection<BigInteger> excludeIds,
            Pageable pageable);

    /**
     * In-stock catalog ids for the home featured grid, highest rating then paid sales.
     *
     * @param paidStatuses order statuses that count as a sale
     * @param pageable     size cap from {@code app.product.featured-size}
     * @return product ids in featured order
     */
    @Query(
            value = """
                    SELECT p.id
                    FROM product p
                    LEFT JOIN (
                        SELECT oi.product_id AS product_id, SUM(oi.quantity) AS sold
                        FROM order_item oi
                        INNER JOIN customer_order o ON o.id = oi.order_id
                        WHERE o.status IN (:paidStatuses)
                        GROUP BY oi.product_id
                    ) sales ON sales.product_id = p.id
                    WHERE p.deleted_at IS NULL
                      AND p.stock_quantity > 0
                    ORDER BY p.rating_avg DESC, COALESCE(sales.sold, 0) DESC, p.id DESC
                    """,
            nativeQuery = true)
    List<Number> findFeaturedIds(
            @Param("paidStatuses") Collection<String> paidStatuses,
            Pageable pageable);

    @Query("""
            SELECT p FROM Product p
            LEFT JOIN FETCH p.category
            WHERE p.id IN :ids
            """)
    List<Product> findWithCategoryByIdIn(@Param("ids") Collection<BigInteger> ids);

    long countByCategory_IdAndDeletedAtIsNull(Long categoryId);

    List<Product> findByDeletedAtIsNullAndNameContainingIgnoreCase(String name, Pageable pageable);

    List<Product> findByDeletedAtIsNullAndImageObjectKeyIsNotNull();
}
