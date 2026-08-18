package backend.dto.checkout;

import java.math.BigDecimal;
import java.math.BigInteger;

/**
 * One purchased line on the order confirmation payload.
 */
public record OrderItemResponse(
        BigInteger productId,
        String productName,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal
) {
}
