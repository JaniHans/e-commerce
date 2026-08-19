package backend.service.checkout;

import backend.dto.checkout.OrderItemResponse;
import backend.dto.checkout.OrderResponse;
import backend.dto.checkout.OrderStatusUpdateResponse;
import backend.dto.checkout.ShippingAddressResponse;
import backend.entity.Order;
import backend.entity.OrderItem;
import backend.entity.OrderShippingAddress;
import backend.entity.Payment;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Maps a persisted order graph to the public confirmation DTO.
 */
public final class CheckoutOrderMapper {

    private CheckoutOrderMapper() {
    }

    /**
     * Confirmation payload without the Stripe client secret.
     *
     * @param order saved order with items, shipping snapshot, and payment
     * @return API confirmation payload
     */
    public static OrderResponse toResponse(Order order) {
        return toResponse(order, null);
    }

    /**
     * @param order               saved order with items, shipping snapshot, and payment
     * @param paymentClientSecret Stripe client secret, or {@code null} to omit
     * @return API confirmation payload
     */
    public static OrderResponse toResponse(Order order, String paymentClientSecret) {
        List<OrderItemResponse> items = order.getOrderItems().stream()
                .map(CheckoutOrderMapper::toItem)
                .toList();
        BigDecimal subtotal = items.stream()
                .map(OrderItemResponse::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        Payment payment = order.getPayment();
        return new OrderResponse(
                order.getId(),
                order.getStatus(),
                items,
                subtotal,
                order.getShippingAmount(),
                subtotal.add(order.getShippingAmount()),
                toAddress(order.getShippingAddress()),
                payment != null ? payment.getProvider() : null,
                payment != null ? payment.getStatus() : null,
                order.getCreatedAt(),
                paymentClientSecret,
                statusUpdates(order),
                CheckoutOrderFactory.ORDER_PENDING.equals(order.getStatus())
        );
    }

    /**
     * Derived timeline from header timestamps (no status-history table).
     */
    static List<OrderStatusUpdateResponse> statusUpdates(Order order) {
        List<OrderStatusUpdateResponse> updates = new ArrayList<>();
        updates.add(new OrderStatusUpdateResponse(
                CheckoutOrderFactory.ORDER_PENDING, order.getCreatedAt()));
        String status = order.getStatus();
        if (status != null
                && !CheckoutOrderFactory.ORDER_PENDING.equals(status)
                && order.getUpdatedAt() != null
                && !order.getUpdatedAt().equals(order.getCreatedAt())) {
            updates.add(new OrderStatusUpdateResponse(status, order.getUpdatedAt()));
        }
        return List.copyOf(updates);
    }

    private static OrderItemResponse toItem(OrderItem item) {
        BigDecimal unit = item.getUnitPriceAtPurchase() != null ? item.getUnitPriceAtPurchase() : BigDecimal.ZERO;
        BigDecimal lineTotal = unit.multiply(BigDecimal.valueOf(item.getQuantity()));
        return new OrderItemResponse(
                item.getProduct() != null ? item.getProduct().getId() : null,
                item.getName(),
                (int) item.getQuantity(),
                unit,
                lineTotal
        );
    }

    private static ShippingAddressResponse toAddress(OrderShippingAddress address) {
        if (address == null) {
            return emptyAddress();
        }
        return new ShippingAddressResponse(
                address.getStreet(),
                address.getCity(),
                address.getState(),
                address.getPostalCode(),
                address.getCountry()
        );
    }

    private static ShippingAddressResponse emptyAddress() {
        return new ShippingAddressResponse("", "", "", "", "");
    }
}
