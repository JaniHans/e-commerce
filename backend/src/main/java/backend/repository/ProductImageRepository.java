package backend.repository;

import backend.entity.ProductImage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.math.BigInteger;
import java.util.List;
import java.util.Optional;

public interface ProductImageRepository extends JpaRepository<ProductImage, Long> {

    List<ProductImage> findByProductIdAndDeletedAtIsNullOrderBySortOrderAsc(BigInteger productId);

    Optional<ProductImage> findByIdAndProductIdAndDeletedAtIsNull(Long id, BigInteger productId);

    long countByProductIdAndDeletedAtIsNull(BigInteger productId);
}
