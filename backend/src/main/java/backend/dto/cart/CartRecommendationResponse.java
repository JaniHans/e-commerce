package backend.dto.cart;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Map;

/**
 * Catalog suggestion shown on the cart page based on current line categories.
 */
public record CartRecommendationResponse(
        BigInteger productId,
        String name,
        BigDecimal price,
        String imageUrl,
        Map<String, String> imageVariants
) {
    public CartRecommendationResponse {
        imageVariants = imageVariants == null ? Map.of() : Map.copyOf(imageVariants);
    }

    public CartRecommendationResponse(
            BigInteger productId,
            String name,
            BigDecimal price,
            String imageUrl) {
        this(productId, name, price, imageUrl, Map.of());
    }
}
