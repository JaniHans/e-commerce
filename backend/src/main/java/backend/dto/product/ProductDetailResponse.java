package backend.dto.product;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Map;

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
        String imageUrl,
        Map<String, String> imageVariants
) {
    public ProductDetailResponse {
        imageVariants = imageVariants == null ? Map.of() : Map.copyOf(imageVariants);
    }

    public ProductDetailResponse(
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
            String imageUrl) {
        this(
                id,
                name,
                description,
                price,
                stockQuantity,
                brand,
                categoryId,
                categoryName,
                ratingAvg,
                ratingCount,
                dimensions,
                imageUrl,
                Map.of());
    }
}
