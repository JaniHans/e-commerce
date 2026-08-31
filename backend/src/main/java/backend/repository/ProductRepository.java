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
            SELECT p FROM Product p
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

    long countByCategory_IdAndDeletedAtIsNull(Long categoryId);
}
