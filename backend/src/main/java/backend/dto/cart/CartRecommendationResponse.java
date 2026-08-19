package backend.dto.cart;

import java.math.BigDecimal;
import java.math.BigInteger;

/**
 * Catalog suggestion shown on the cart page based on current line categories.
 */
public record CartRecommendationResponse(
        BigInteger productId,
        String name,
        BigDecimal price,
        String imageUrl
) {
}
