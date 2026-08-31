package backend.dto.order;

import backend.dto.checkout.OrderItemResponse;
import backend.dto.checkout.OrderStatusUpdateResponse;
import backend.dto.checkout.ShippingAddressResponse;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.List;

/**
 * Full admin order payload including decrypted customer contact for fulfilment.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AdminOrderDetailResponse(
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
        List<OrderStatusUpdateResponse> statusUpdates,
        boolean cancellable,
        boolean refundable,
        String trackingNumber,
        String deliveryWindow,
        String customerEmail,
        String customerFirstName,
        String customerLastName,
        String customerPhone,
        boolean guest
) {
}
