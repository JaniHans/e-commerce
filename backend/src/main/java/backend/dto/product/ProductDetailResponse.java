package backend.dto.product;

import java.math.BigDecimal;
import java.math.BigInteger;

public record ProductDetailResponse(
        BigInteger id,
        String name,
        String description,
        BigDecimal price,
        long stockQuantity,
        String brand,
        Long categoryId,
        String categoryName,
        BigDecimal ratingAvg,
        int ratingCount,
        DimensionsDto dimensions,
        String imageUrl
) {
}
