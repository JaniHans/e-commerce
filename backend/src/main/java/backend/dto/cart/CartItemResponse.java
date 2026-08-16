package backend.dto.cart;

import java.math.BigDecimal;
import java.math.BigInteger;

public record CartItemResponse(
        BigInteger id,
        BigInteger productId,
        String productName,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal,
        String imageUrl
) {
}
