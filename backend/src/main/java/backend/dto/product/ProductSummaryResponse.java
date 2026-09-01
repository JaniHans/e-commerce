package backend.dto.product;

import java.math.BigDecimal;
import java.math.BigInteger;

public record ProductSummaryResponse(
        BigInteger id,
        String name,
        BigDecimal price,
        String brand,
        Long categoryId,
        String categoryName,
        BigDecimal ratingAvg,
        int ratingCount,
        String imageUrl,
        boolean inStock,
        String descriptionExcerpt
) {
}
