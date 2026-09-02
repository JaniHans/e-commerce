package backend.dto.product;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Map;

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
        String descriptionExcerpt,
        Map<String, String> imageVariants
) {
    public ProductSummaryResponse {
        imageVariants = imageVariants == null ? Map.of() : Map.copyOf(imageVariants);
    }

    public ProductSummaryResponse(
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
            String descriptionExcerpt) {
        this(
                id,
                name,
                price,
                brand,
                categoryId,
                categoryName,
                ratingAvg,
                ratingCount,
                imageUrl,
                inStock,
                descriptionExcerpt,
                Map.of());
    }
}
