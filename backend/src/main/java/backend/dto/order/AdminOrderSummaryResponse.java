package backend.dto.order;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;

/**
 * Admin list row for a customer (or guest) order. Includes contact fields needed
 * to fulfil the order; never includes Stripe ids or card data.
 */
public record AdminOrderSummaryResponse(
        BigInteger id,
        String status,
        Instant createdAt,
        BigDecimal total,
        String customerEmail,
        String customerName,
        boolean guest,
        String paymentStatus,
        boolean cancellable,
        boolean refundable,
        String trackingNumber
) {
}
