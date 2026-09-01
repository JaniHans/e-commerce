package backend.service.order;

import backend.dto.checkout.OrderResponse;
import backend.entity.Order;
import backend.entity.Payment;
import backend.exception.OrderNotCancellableException;
import backend.exception.OrderNotRefundableException;
import backend.exception.ResourceNotFoundException;
import backend.messaging.AfterCommitPaymentStatus;
import backend.messaging.PaymentStatusMessage;
import backend.messaging.PaymentStatusPublisher;
import backend.repository.OrderRepository;
import backend.repository.OrderStatusEventRepository;
import backend.service.checkout.CheckoutOrderFactory;
import backend.service.checkout.CheckoutOrderMapper;
import backend.service.delivery.DeliveryOptionService;
import backend.service.payment.OrderPaymentSettlementService;
import backend.service.payment.StripePaymentClient;
import backend.service.payment.StripePaymentIntent;
import jakarta.persistence.EntityManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.util.UUID;

/**
 * Shopper- and admin-initiated cancel/refund. Stock restore runs only inside
 * {@link OrderPaymentSettlementService#settle}.
 */
@Slf4j
@Service
public class OrderCancellationService {

    private static final String STRIPE_SUCCEEDED = "succeeded";
    private static final String STRIPE_CANCELED = "canceled";

    private final OrderRepository orderRepository;
    private final OrderStatusEventRepository orderStatusEventRepository;
    private final StripePaymentClient stripePaymentClient;
    private final OrderPaymentSettlementService orderPaymentSettlementService;
    private final PaymentStatusPublisher paymentStatusPublisher;
    private final EntityManager entityManager;
    private final DeliveryOptionService deliveryOptionService;

    public OrderCancellationService(
            OrderRepository orderRepository,
            OrderStatusEventRepository orderStatusEventRepository,
            StripePaymentClient stripePaymentClient,
            OrderPaymentSettlementService orderPaymentSettlementService,
            PaymentStatusPublisher paymentStatusPublisher,
            EntityManager entityManager,
            DeliveryOptionService deliveryOptionService) {
        this.orderRepository = orderRepository;
        this.orderStatusEventRepository = orderStatusEventRepository;
        this.stripePaymentClient = stripePaymentClient;
        this.orderPaymentSettlementService = orderPaymentSettlementService;
        this.paymentStatusPublisher = paymentStatusPublisher;
        this.entityManager = entityManager;
        this.deliveryOptionService = deliveryOptionService;
    }

    /**
     * Cancels a pending or paid order owned by {@code userId}.
     *
     * @param userId  JWT subject
     * @param orderId path id
     * @return cancelled order payload
     */
    @Transactional
    public OrderResponse cancel(UUID userId, BigInteger orderId) {
        Order order = locked(orderId);
        OrderQueryService.requireOwner(order, userId);
        applyCancelOrRefund(order, CheckoutOrderFactory.ACTOR_USER, false);
        return mapped(orderId);
    }

    /**
     * Admin cancel of a pending order (PaymentIntent cancel). Paid orders use {@link #refund}.
     *
     * @param orderId path id
     * @return cancelled order payload
     */
    @Transactional
    public OrderResponse cancelAsAdmin(BigInteger orderId) {
        Order order = locked(orderId);
        if (!CheckoutOrderFactory.ORDER_PENDING.equals(order.getStatus())) {
            log.info("Admin cancel rejected; not pending [orderId={}, status={}]", orderId, order.getStatus());
            throw new OrderNotCancellableException();
        }
        applyCancelOrRefund(order, CheckoutOrderFactory.ACTOR_ADMIN, false);
        return mapped(orderId);
    }

    /**
     * Refunds a paid, unprocessed order. Restores stock and does not restore the cart.
     *
     * @param orderId path id
     * @param actor   {@code USER} or {@code ADMIN}
     * @return cancelled/refunded payload
     */
    @Transactional
    public OrderResponse refund(BigInteger orderId, String actor) {
        Order order = locked(orderId);
        if (alreadyRefunded(order)) {
            refundOnStripe(order);
            return mapped(orderId);
        }
        if (!CheckoutOrderFactory.ORDER_PAID.equals(order.getStatus())) {
            log.info("Refund rejected; not paid [orderId={}, status={}]", orderId, order.getStatus());
            throw new OrderNotRefundableException();
        }
        applyCancelOrRefund(order, actor, true);
        return mapped(orderId);
    }

    private void applyCancelOrRefund(Order order, String actor, boolean requirePaidRefund) {
        BigInteger orderId = order.getId();
        String status = order.getStatus();
        if (CheckoutOrderFactory.ORDER_PENDING.equals(status)) {
            applyPendingCancel(order, actor);
            return;
        }
        if (CheckoutOrderFactory.ORDER_PAID.equals(status)) {
            applyPaidRefund(order, actor);
            return;
        }
        if (alreadyRefunded(order)) {
            refundOnStripe(order);
            return;
        }
        log.info("Cancel rejected; processed [orderId={}, status={}]", orderId, status);
        if (requirePaidRefund) {
            throw new OrderNotRefundableException();
        }
        throw new OrderNotCancellableException();
    }

    private void applyPendingCancel(Order order, String actor) {
        BigInteger orderId = order.getId();
        Payment payment = order.getPayment();
        String paymentIntentId = payment == null ? null : payment.getProviderReference();
        if (paymentIntentId != null && !paymentIntentId.isBlank()) {
            StripePaymentIntent intent = stripePaymentClient.retrievePaymentIntent(paymentIntentId);
            if (STRIPE_SUCCEEDED.equals(intent.status())) {
                applyPaidRefund(order, actor);
                return;
            }
            if (!STRIPE_CANCELED.equals(intent.status())) {
                stripePaymentClient.cancelPaymentIntent(paymentIntentId);
            }
        }
        PaymentStatusMessage message = new PaymentStatusMessage(
                "cancel:" + orderId,
                orderId,
                paymentIntentId,
                PaymentStatusMessage.CANCELED,
                null,
                actor);
        OrderPaymentSettlementService.Outcome outcome = orderPaymentSettlementService.settle(message);
        entityManager.clear();
        if (outcome == OrderPaymentSettlementService.Outcome.APPLIED_FAILED
                || outcome == OrderPaymentSettlementService.Outcome.ALREADY_TERMINAL) {
            AfterCommitPaymentStatus.publish(paymentStatusPublisher, message);
            if (outcome == OrderPaymentSettlementService.Outcome.APPLIED_FAILED) {
                return;
            }
            if (CheckoutOrderFactory.ORDER_CANCELLED.equals(loadOrder(orderId).getStatus())) {
                return;
            }
        }
        log.info("Cancel rejected; settlement did not cancel [orderId={}, outcome={}]", orderId, outcome);
        throw new OrderNotCancellableException();
    }

    private void applyPaidRefund(Order order, String actor) {
        BigInteger orderId = order.getId();
        Payment payment = order.getPayment();
        String paymentIntentId = payment == null ? null : payment.getProviderReference();
        PaymentStatusMessage message = new PaymentStatusMessage(
                "refund:" + orderId,
                orderId,
                paymentIntentId,
                PaymentStatusMessage.REFUNDED,
                null,
                actor);
        OrderPaymentSettlementService.Outcome outcome = orderPaymentSettlementService.settle(message);
        entityManager.clear();
        if (!settlementRefunded(orderId, outcome)) {
            log.info("Refund rejected; settlement did not refund [orderId={}, outcome={}]", orderId, outcome);
            throw new OrderNotRefundableException();
        }
        AfterCommitPaymentStatus.publish(paymentStatusPublisher, message);
        refundOnStripe(orderId, paymentIntentId);
    }

    private boolean settlementRefunded(BigInteger orderId, OrderPaymentSettlementService.Outcome outcome) {
        if (outcome == OrderPaymentSettlementService.Outcome.APPLIED_REFUNDED) {
            return true;
        }
        if (outcome != OrderPaymentSettlementService.Outcome.ALREADY_TERMINAL) {
            return false;
        }
        return alreadyRefunded(loadOrder(orderId));
    }

    private void refundOnStripe(Order order) {
        Payment payment = order.getPayment();
        refundOnStripe(order.getId(), payment == null ? null : payment.getProviderReference());
    }

    private void refundOnStripe(BigInteger orderId, String paymentIntentId) {
        if (paymentIntentId == null || paymentIntentId.isBlank()) {
            return;
        }
        try {
            stripePaymentClient.createRefund(paymentIntentId, orderId, "refund-" + orderId);
        } catch (RuntimeException exception) {
            log.error("Stripe refund failed after settlement [orderId={}]", orderId, exception);
            throw exception;
        }
    }

    private static boolean alreadyRefunded(Order order) {
        Payment payment = order.getPayment();
        return CheckoutOrderFactory.ORDER_CANCELLED.equals(order.getStatus())
                && payment != null
                && CheckoutOrderFactory.PAYMENT_REFUNDED.equals(payment.getStatus());
    }

    private Order locked(BigInteger orderId) {
        return loadOrder(orderId);
    }

    private Order loadOrder(BigInteger orderId) {
        return orderRepository.findWithSettlementGraphById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
    }

    private OrderResponse mapped(BigInteger orderId) {
        Order cancelled = orderRepository.findWithDetailGraphById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        return CheckoutOrderMapper.toResponse(
                cancelled,
                orderStatusEventRepository.findByOrder_IdOrderByOccurredAtAscIdAsc(orderId),
                deliveryOptionService.findIncludingInactive(cancelled.getShippingMethod()).orElse(null));
    }
}
