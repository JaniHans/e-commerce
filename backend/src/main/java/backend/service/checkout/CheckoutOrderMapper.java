package backend.service.checkout;

import backend.dto.checkout.OrderItemResponse;
import backend.dto.checkout.OrderResponse;
import backend.dto.checkout.OrderStatusUpdateResponse;
import backend.dto.checkout.ShippingAddressResponse;
import backend.dto.delivery.DeliveryOptionResponse;
import backend.entity.Order;
import backend.entity.OrderItem;
import backend.entity.OrderShippingAddress;
import backend.entity.OrderStatusEvent;
import backend.entity.Payment;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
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
        return toResponse(order, null, order.getStatusEvents(), null);
    }

    /**
     * Confirmation payload without the Stripe client secret.
     *
     * @param order    saved order with items, shipping snapshot, and payment
     * @param delivery shipping option for the stored method, or {@code null} when unknown
     * @return API confirmation payload
     */
    public static OrderResponse toResponse(Order order, DeliveryOptionResponse delivery) {
        return toResponse(order, null, order.getStatusEvents(), delivery);
    }

    /**
     * @param order               saved order with items, shipping snapshot, and payment
     * @param paymentClientSecret Stripe client secret, or {@code null} to omit
     * @return API confirmation payload
     */
    public static OrderResponse toResponse(Order order, String paymentClientSecret) {
        return toResponse(order, paymentClientSecret, order.getStatusEvents(), null);
    }

    /**
     * @param order               saved order with items, shipping snapshot, and payment
     * @param paymentClientSecret Stripe client secret, or {@code null} to omit
     * @param delivery            shipping option for the stored method, or {@code null}
     * @return API confirmation payload
     */
    public static OrderResponse toResponse(
            Order order,
            String paymentClientSecret,
            DeliveryOptionResponse delivery) {
        return toResponse(order, paymentClientSecret, order.getStatusEvents(), delivery);
    }

    /**
     * @param order  saved order
     * @param events timeline rows for this order
     * @return public payload without a client secret
     */
    public static OrderResponse toResponse(Order order, List<OrderStatusEvent> events) {
        return toResponse(order, null, events, null);
    }

    /**
     * @param order    saved order
     * @param events   timeline rows for this order
     * @param delivery shipping option for the stored method, or {@code null}
     * @return public payload without a client secret
     */
    public static OrderResponse toResponse(
            Order order,
            List<OrderStatusEvent> events,
            DeliveryOptionResponse delivery) {
        return toResponse(order, null, events, delivery);
    }

    /**
     * @param order               saved order
     * @param paymentClientSecret Stripe client secret, or {@code null} to omit
     * @param events              timeline rows, or {@code null} to fall back to the order graph
     * @param delivery            shipping option for the stored method, or {@code null}
     * @return public payload
     */
    public static OrderResponse toResponse(
            Order order,
            String paymentClientSecret,
            List<OrderStatusEvent> events,
            DeliveryOptionResponse delivery) {
        List<OrderItemResponse> items = order.getOrderItems() == null
                ? List.of()
                : order.getOrderItems().stream()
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
                subtotal.add(order.getShippingAmount() == null ? BigDecimal.ZERO : order.getShippingAmount()),
                toAddress(order.getShippingAddress()),
                payment != null ? payment.getProvider() : null,
                payment != null ? payment.getStatus() : null,
                order.getCreatedAt(),
                paymentClientSecret,
                statusUpdates(order, events),
                isCancellable(order.getStatus()),
                blankToNull(order.getTrackingNumber()),
                delivery == null ? null : delivery.estimatedDaysMin(),
                delivery == null ? null : delivery.estimatedDaysMax()
        );
    }

    public static boolean isCancellable(String status) {
        return CheckoutOrderFactory.ORDER_PENDING.equals(status)
                || CheckoutOrderFactory.ORDER_PAID.equals(status);
    }

    static List<OrderStatusUpdateResponse> statusUpdates(Order order, List<OrderStatusEvent> events) {
        List<OrderStatusEvent> source = events != null ? events : order.getStatusEvents();
        if (source != null && !source.isEmpty()) {
            return source.stream()
                    .sorted(Comparator
                            .comparing(OrderStatusEvent::getOccurredAt, Comparator.nullsLast(Comparator.naturalOrder()))
                            .thenComparing(OrderStatusEvent::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                    .map(event -> new OrderStatusUpdateResponse(event.getStatus(), event.getOccurredAt()))
                    .toList();
        }
        return derivedStatusUpdates(order);
    }

    /**
     * Fallback timeline from header timestamps when no event rows are loaded.
     */
    static List<OrderStatusUpdateResponse> derivedStatusUpdates(Order order) {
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

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value;
    }
}
