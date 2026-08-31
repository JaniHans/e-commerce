package backend.service.order;

import backend.dto.order.AdminOrderDetailResponse;
import backend.dto.order.AdminOrderPatchRequest;
import backend.entity.Order;
import backend.enums.DeliveryWindow;
import backend.exception.OrderStatusConflictException;
import backend.exception.ResourceNotFoundException;
import backend.messaging.AfterCommitOrderStatus;
import backend.messaging.OrderStatusMessage;
import backend.messaging.OrderStatusPublisher;
import backend.repository.OrderRepository;
import backend.repository.OrderStatusEventRepository;
import backend.service.checkout.CheckoutOrderFactory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.time.Instant;
import java.util.Locale;

/**
 * Admin fulfilment transitions (ship/deliver) and queued status apply.
 */
@Slf4j
@Service
public class AdminOrderCommandService {

    private final OrderRepository orderRepository;
    private final OrderStatusEventRepository orderStatusEventRepository;
    private final OrderCancellationService orderCancellationService;
    private final OrderStatusPublisher orderStatusPublisher;

    public AdminOrderCommandService(
            OrderRepository orderRepository,
            OrderStatusEventRepository orderStatusEventRepository,
            OrderCancellationService orderCancellationService,
            OrderStatusPublisher orderStatusPublisher) {
        this.orderRepository = orderRepository;
        this.orderStatusEventRepository = orderStatusEventRepository;
        this.orderCancellationService = orderCancellationService;
        this.orderStatusPublisher = orderStatusPublisher;
    }

    /**
     * Applies an allow-listed status change. Cancel/refund delegate to cancellation.
     *
     * @param orderId path id
     * @param request target status and optional tracking
     * @return updated admin detail
     */
    @Transactional
    public AdminOrderDetailResponse patch(BigInteger orderId, AdminOrderPatchRequest request) {
        String target = normalizeStatus(request == null ? null : request.status());
        if (CheckoutOrderFactory.ORDER_CANCELLED.equals(target)) {
            Order current = orderRepository.findById(orderId)
                    .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
            if (CheckoutOrderFactory.ORDER_PENDING.equals(current.getStatus())) {
                orderCancellationService.cancelAsAdmin(orderId);
            } else if (CheckoutOrderFactory.ORDER_PAID.equals(current.getStatus())) {
                orderCancellationService.refund(orderId, CheckoutOrderFactory.ACTOR_ADMIN);
            } else {
                throw new OrderStatusConflictException();
            }
            return loaded(orderId);
        }
        if (CheckoutOrderFactory.ORDER_SHIPPED.equals(target)
                || CheckoutOrderFactory.ORDER_DELIVERED.equals(target)) {
            String deliveryWindow = DeliveryWindow.requireKnownOrBlank(
                    request == null ? null : request.deliveryWindow());
            applyTransition(
                    orderId,
                    target,
                    request == null ? null : request.trackingNumber(),
                    deliveryWindow,
                    true);
            return loaded(orderId);
        }
        throw new IllegalArgumentException("Unsupported status value: " + (request == null ? null : request.status()));
    }

    /**
     * Admin refund of a paid order.
     *
     * @param orderId path id
     * @return updated admin detail
     */
    @Transactional
    public AdminOrderDetailResponse refund(BigInteger orderId) {
        orderCancellationService.refund(orderId, CheckoutOrderFactory.ACTOR_ADMIN);
        return loaded(orderId);
    }

    /**
     * Idempotent consumer path: no-op when already at the target status.
     *
     * @param message queued status update
     */
    @Transactional
    public void applyQueuedStatus(OrderStatusMessage message) {
        Order order = locked(message.orderId());
        if (message.status() != null && message.status().equals(order.getStatus())) {
            log.info("Queued order status no-op [orderId={}, status={}]", message.orderId(), message.status());
            return;
        }
        applyTransition(message.orderId(), message.status(), message.trackingNumber(), null, false);
    }

    private void applyTransition(
            BigInteger orderId,
            String target,
            String trackingNumber,
            String deliveryWindow,
            boolean publish) {
        Order order = locked(orderId);
        String current = order.getStatus();
        if (target != null && target.equals(current)) {
            if (trackingNumber != null && !trackingNumber.isBlank()) {
                order.setTrackingNumber(trackingNumber.trim());
                order.setUpdatedAt(Instant.now());
            }
            return;
        }
        if (CheckoutOrderFactory.ORDER_SHIPPED.equals(target)) {
            if (!CheckoutOrderFactory.ORDER_PAID.equals(current)) {
                log.info("Ship rejected [orderId={}, status={}]", orderId, current);
                throw new OrderStatusConflictException();
            }
            if (deliveryWindow == null) {
                throw new IllegalArgumentException("Delivery window is required when marking an order as shipped");
            }
            order.setEstimatedDeliveryWindow(deliveryWindow);
        } else if (CheckoutOrderFactory.ORDER_DELIVERED.equals(target)) {
            if (!CheckoutOrderFactory.ORDER_SHIPPED.equals(current)) {
                log.info("Deliver rejected [orderId={}, status={}]", orderId, current);
                throw new OrderStatusConflictException();
            }
        } else {
            throw new OrderStatusConflictException();
        }
        Instant now = Instant.now();
        order.setStatus(target);
        order.setUpdatedAt(now);
        if (trackingNumber != null && !trackingNumber.isBlank()) {
            order.setTrackingNumber(trackingNumber.trim());
        }
        order.addStatusEvent(target, CheckoutOrderFactory.ACTOR_ADMIN, now, blankToNull(trackingNumber));
        log.info("Order status updated [orderId={}, status={}]", orderId, target);
        if (publish) {
            AfterCommitOrderStatus.publish(orderStatusPublisher, new OrderStatusMessage(
                    "admin-status:" + orderId + ":" + target,
                    orderId,
                    target,
                    CheckoutOrderFactory.ACTOR_ADMIN,
                    blankToNull(order.getTrackingNumber())));
        }
    }

    private Order locked(BigInteger orderId) {
        return orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
    }

    private AdminOrderDetailResponse loaded(BigInteger orderId) {
        Order order = orderRepository.findWithDetailGraphById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        return AdminOrderQueryService.toDetail(
                order, orderStatusEventRepository.findByOrder_IdOrderByOccurredAtAscIdAsc(orderId));
    }

    private static String normalizeStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Status is required");
        }
        return raw.toLowerCase(Locale.ROOT);
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
