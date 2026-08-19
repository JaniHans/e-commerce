package backend.dto.checkout;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.List;

/**
 * Confirmation payload for {@code POST /api/checkout} (HTTP 201) and payment confirm.
 * <p>
 * {@code paymentClientSecret} is present only on order placement so Stripe.js
 * can confirm the PaymentIntent. It is never persisted.
 * </p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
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
        Instant createdAt,
        String paymentClientSecret
) {
}
