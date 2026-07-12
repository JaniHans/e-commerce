package backend.dto.product;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;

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
        List<ProductImageResponse> images
) {
}
