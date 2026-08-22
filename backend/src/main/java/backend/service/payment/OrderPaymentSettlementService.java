package backend.service.payment;

import backend.entity.Order;
import backend.entity.OrderItem;
import backend.entity.Payment;
import backend.event.OrderPaymentFailedEvent;
import backend.event.OrderPlacedEvent;
import backend.event.OrderRefundedEvent;
import backend.exception.InsufficientStockException;
import backend.exception.ResourceNotFoundException;
import backend.messaging.PaymentStatusMessage;
import backend.repository.OrderRepository;
import backend.service.cart.CartService;
import backend.service.checkout.CheckoutOrderFactory;
import backend.service.inventory.InventoryStockService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Applies a terminal payment outcome. Webhook and confirm share this path
 * so status, email, and stock restore cannot run twice for the same terminal state.
 * <p>
 * A retryable Stripe decline ({@code failed}) does not cancel the order.
 * {@code succeeded} may follow {@code cancelled} when the shopper pays after a
 * prior cancel; stock is held again. Re-hold failure refunds Stripe instead of
 * marking the order paid.
 * </p>
 */
@Slf4j
@Service
public class OrderPaymentSettlementService {

    public enum Outcome {
        APPLIED_PAID,
        APPLIED_FAILED,
        APPLIED_REFUNDED,
        ALREADY_TERMINAL,
        IGNORED_RETRYABLE;

        /**
         * @return {@code true} when this call performed a first status transition
         */
        public boolean isApplied() {
            return this == APPLIED_PAID || this == APPLIED_FAILED || this == APPLIED_REFUNDED;
        }
    }

    private final OrderRepository orderRepository;
    private final InventoryStockService inventoryStockService;
    private final ApplicationEventPublisher eventPublisher;
    private final CartService cartService;
    private final StripePaymentClient stripePaymentClient;

    public OrderPaymentSettlementService(
            OrderRepository orderRepository,
            InventoryStockService inventoryStockService,
            ApplicationEventPublisher eventPublisher,
            CartService cartService,
            StripePaymentClient stripePaymentClient) {
        this.orderRepository = orderRepository;
        this.inventoryStockService = inventoryStockService;
        this.eventPublisher = eventPublisher;
        this.cartService = cartService;
        this.stripePaymentClient = stripePaymentClient;
    }

    /**
     * @param message queue, webhook, or confirm payload (no PII)
     * @return whether this call applied a first transition
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Outcome settle(PaymentStatusMessage message) {
        Order order = orderRepository.findByIdForUpdate(message.orderId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        initializeSettlementGraph(order);
        Payment payment = order.getPayment();
        if (payment == null) {
            throw new ResourceNotFoundException("Order not found");
        }
        if (message.paymentIntentId() != null
                && payment.getProviderReference() != null
                && !payment.getProviderReference().equals(message.paymentIntentId())) {
            log.warn("Settlement ignored; paymentIntent mismatch [orderId={}]", order.getId());
            return Outcome.ALREADY_TERMINAL;
        }

        boolean alreadyPaid = CheckoutOrderFactory.ORDER_PAID.equals(order.getStatus())
                && CheckoutOrderFactory.PAYMENT_SUCCEEDED.equals(payment.getStatus());
        boolean alreadyFailed = CheckoutOrderFactory.ORDER_CANCELLED.equals(order.getStatus())
                && CheckoutOrderFactory.PAYMENT_FAILED.equals(payment.getStatus());
        boolean alreadyRefunded = CheckoutOrderFactory.ORDER_CANCELLED.equals(order.getStatus())
                && CheckoutOrderFactory.PAYMENT_REFUNDED.equals(payment.getStatus());

        if (PaymentStatusMessage.SUCCEEDED.equals(message.status())) {
            if (alreadyPaid) {
                log.info("Settlement no-op; already paid [orderId={}]", order.getId());
                return Outcome.ALREADY_TERMINAL;
            }
            if (alreadyFailed) {
                try {
                    inventoryStockService.decrementForOrderItems(order.getOrderItems());
                } catch (InsufficientStockException exception) {
                    refundLateSuccess(order, payment, message);
                    return Outcome.APPLIED_REFUNDED;
                }
            }
            applyPaid(order, payment, message);
            return Outcome.APPLIED_PAID;
        }

        if (PaymentStatusMessage.CANCELED.equals(message.status())) {
            if (alreadyPaid) {
                log.info("Settlement ignored cancel; already paid [orderId={}]", order.getId());
                return Outcome.ALREADY_TERMINAL;
            }
            if (alreadyFailed || alreadyRefunded) {
                log.info("Settlement no-op; already cancelled [orderId={}]", order.getId());
                return Outcome.ALREADY_TERMINAL;
            }
            applyFailed(order, payment, message);
            cartService.restoreOrderItems(order);
            return Outcome.APPLIED_FAILED;
        }

        if (PaymentStatusMessage.REFUNDED.equals(message.status())) {
            if (alreadyRefunded) {
                log.info("Settlement no-op; already refunded [orderId={}]", order.getId());
                return Outcome.ALREADY_TERMINAL;
            }
            if (alreadyFailed) {
                log.info("Settlement no-op; already cancelled [orderId={}]", order.getId());
                return Outcome.ALREADY_TERMINAL;
            }
            boolean unprocessed = CheckoutOrderFactory.ORDER_PENDING.equals(order.getStatus())
                    || CheckoutOrderFactory.ORDER_PAID.equals(order.getStatus());
            if (!unprocessed) {
                log.info("Settlement ignored refund; order already processed [orderId={}, status={}]",
                        order.getId(), order.getStatus());
                return Outcome.ALREADY_TERMINAL;
            }
            applyRefunded(order, payment, message);
            return Outcome.APPLIED_REFUNDED;
        }

        log.info("Retryable payment decline ignored [orderId={}, status={}]",
                order.getId(), message.status());
        return Outcome.IGNORED_RETRYABLE;
    }

    private void refundLateSuccess(Order order, Payment payment, PaymentStatusMessage message) {
        String paymentIntentId = payment.getProviderReference();
        if (paymentIntentId == null || paymentIntentId.isBlank()) {
            paymentIntentId = message.paymentIntentId();
        }
        try {
            stripePaymentClient.createRefund(
                    paymentIntentId,
                    order.getId(),
                    "late-success-refund-" + order.getId());
        } catch (RuntimeException exception) {
            log.error("Late-success Stripe refund failed [orderId={}]", order.getId(), exception);
            throw exception;
        }
        applyRefunded(order, payment, message);
    }

    private void applyPaid(Order order, Payment payment, PaymentStatusMessage message) {
        Instant now = Instant.now();
        payment.setStatus(CheckoutOrderFactory.PAYMENT_SUCCEEDED);
        payment.setUpdatedAt(now);
        order.setStatus(CheckoutOrderFactory.ORDER_PAID);
        order.setUpdatedAt(now);
        order.addStatusEvent(CheckoutOrderFactory.ORDER_PAID, actor(message), now, null);
        log.info("Order marked paid [orderId={}, paymentIntentId={}, eventId={}]",
                order.getId(), message.paymentIntentId(), message.eventId());
        eventPublisher.publishEvent(new OrderPlacedEvent(order.getId(), order.getStatus()));
    }

    private void applyFailed(Order order, Payment payment, PaymentStatusMessage message) {
        Instant now = Instant.now();
        payment.setStatus(CheckoutOrderFactory.PAYMENT_FAILED);
        payment.setUpdatedAt(now);
        order.setStatus(CheckoutOrderFactory.ORDER_CANCELLED);
        order.setUpdatedAt(now);
        order.addStatusEvent(CheckoutOrderFactory.ORDER_CANCELLED, actor(message), now, null);
        inventoryStockService.restoreForOrderItems(order.getOrderItems());
        log.info("Order cancelled after failed payment [orderId={}, paymentIntentId={}, eventId={}]",
                order.getId(), message.paymentIntentId(), message.eventId());
        eventPublisher.publishEvent(new OrderPaymentFailedEvent(order.getId(), order.getStatus()));
    }

    private void applyRefunded(Order order, Payment payment, PaymentStatusMessage message) {
        boolean restoreStock = !CheckoutOrderFactory.ORDER_CANCELLED.equals(order.getStatus());
        Instant now = Instant.now();
        payment.setStatus(CheckoutOrderFactory.PAYMENT_REFUNDED);
        payment.setUpdatedAt(now);
        order.setStatus(CheckoutOrderFactory.ORDER_CANCELLED);
        order.setUpdatedAt(now);
        order.addStatusEvent(CheckoutOrderFactory.ORDER_CANCELLED, actor(message), now, "refunded");
        if (restoreStock) {
            inventoryStockService.restoreForOrderItems(order.getOrderItems());
        }
        log.info("Order refunded [orderId={}, paymentIntentId={}, eventId={}]",
                order.getId(), message.paymentIntentId(), message.eventId());
        eventPublisher.publishEvent(new OrderRefundedEvent(order.getId(), order.getStatus()));
    }

    private static String actor(PaymentStatusMessage message) {
        if (message.actor() == null || message.actor().isBlank()) {
            return CheckoutOrderFactory.ACTOR_SYSTEM;
        }
        return message.actor();
    }

    /**
     * Touches lazy payment and line items while the lock transaction is open.
     */
    private static void initializeSettlementGraph(Order order) {
        if (order.getPayment() != null) {
            order.getPayment().getId();
        }
        if (order.getUser() != null) {
            order.getUser().getId();
        }
        List<OrderItem> items = order.getOrderItems();
        if (items == null) {
            return;
        }
        for (OrderItem item : items) {
            if (item.getProduct() != null) {
                item.getProduct().getId();
            }
        }
    }
}
