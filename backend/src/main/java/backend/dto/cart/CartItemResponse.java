package backend.dto.cart;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Map;

public record CartItemResponse(
        BigInteger id,
        BigInteger productId,
        String productName,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal,
        String imageUrl,
        Map<String, String> imageVariants
) {
    public CartItemResponse {
        imageVariants = imageVariants == null ? Map.of() : Map.copyOf(imageVariants);
    }

    public CartItemResponse(
            BigInteger id,
            BigInteger productId,
            String productName,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal lineTotal,
            String imageUrl) {
        this(id, productId, productName, quantity, unitPrice, lineTotal, imageUrl, Map.of());
    }
}
