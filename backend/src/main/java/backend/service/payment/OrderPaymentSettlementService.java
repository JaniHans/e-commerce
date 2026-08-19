package backend.service.payment;

import backend.entity.Order;
import backend.entity.Payment;
import backend.event.OrderPaymentFailedEvent;
import backend.event.OrderPlacedEvent;
import backend.exception.ResourceNotFoundException;
import backend.messaging.PaymentStatusMessage;
import backend.repository.OrderRepository;
import backend.service.checkout.CheckoutOrderFactory;
import backend.service.inventory.InventoryStockService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Applies a terminal payment outcome once. Webhook consumer and confirm share this path
 * so status, email, and stock restore cannot run twice.
 */
@Slf4j
@Service
public class OrderPaymentSettlementService {

    public enum Outcome {
        APPLIED_PAID,
        APPLIED_FAILED,
        ALREADY_TERMINAL
    }

    private final OrderRepository orderRepository;
    private final InventoryStockService inventoryStockService;
    private final ApplicationEventPublisher eventPublisher;

    public OrderPaymentSettlementService(
            OrderRepository orderRepository,
            InventoryStockService inventoryStockService,
            ApplicationEventPublisher eventPublisher) {
        this.orderRepository = orderRepository;
        this.inventoryStockService = inventoryStockService;
        this.eventPublisher = eventPublisher;
    }

    /**
     * @param message queue or confirm payload (no PII)
     * @return whether this call applied a first transition
     */
    @Transactional
    public Outcome settle(PaymentStatusMessage message) {
        Order order = orderRepository.findByIdForUpdate(message.orderId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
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
        if (alreadyPaid || alreadyFailed) {
            log.info("Settlement no-op; already terminal [orderId={}, status={}, paymentStatus={}]",
                    order.getId(), order.getStatus(), payment.getStatus());
            return Outcome.ALREADY_TERMINAL;
        }

        if (PaymentStatusMessage.SUCCEEDED.equals(message.status())) {
            applyPaid(order, payment, message);
            return Outcome.APPLIED_PAID;
        }
        applyFailed(order, payment, message);
        return Outcome.APPLIED_FAILED;
    }

    private void applyPaid(Order order, Payment payment, PaymentStatusMessage message) {
        Instant now = Instant.now();
        payment.setStatus(CheckoutOrderFactory.PAYMENT_SUCCEEDED);
        payment.setUpdatedAt(now);
        order.setStatus(CheckoutOrderFactory.ORDER_PAID);
        order.setUpdatedAt(now);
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
        inventoryStockService.restoreForOrderItems(order.getOrderItems());
        log.info("Order cancelled after failed payment [orderId={}, paymentIntentId={}, eventId={}]",
                order.getId(), message.paymentIntentId(), message.eventId());
        eventPublisher.publishEvent(new OrderPaymentFailedEvent(order.getId(), order.getStatus()));
    }
}
