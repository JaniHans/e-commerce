package backend.dto.checkout;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.List;

/**
 * Confirmation payload for {@code POST /api/checkout} (HTTP 201).
 */
public record OrderResponse(
        BigInteger id,
        String status,
        List<OrderItemResponse> items,
        BigDecimal subtotal,
        BigDecimal shippingAmount,
        BigDecimal total,
        ShippingAddressResponse shippingAddress,
        String paymentMethod,
        String paymentStatus,
        Instant createdAt
) {
}
