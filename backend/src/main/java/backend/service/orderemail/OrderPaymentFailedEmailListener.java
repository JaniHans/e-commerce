package backend.service.orderemail;

import backend.entity.Order;
import backend.entity.OrderCustomerDetails;
import backend.event.OrderPaymentFailedEvent;
import backend.repository.OrderRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends a payment-failed mail after the first pending → cancelled commit.
 */
@Slf4j
@Component
public class OrderPaymentFailedEmailListener {

    static final String ORDER_CANCELLED = "cancelled";

    private final OrderRepository orderRepository;
    private final OrderConfirmationEmailService orderConfirmationEmailService;

    public OrderPaymentFailedEmailListener(
            OrderRepository orderRepository,
            OrderConfirmationEmailService orderConfirmationEmailService) {
        this.orderRepository = orderRepository;
        this.orderConfirmationEmailService = orderConfirmationEmailService;
    }

    /**
     * @param event cancelled-order event published after failed payment settlement
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onPaymentFailed(OrderPaymentFailedEvent event) {
        if (!ORDER_CANCELLED.equals(event.status())) {
            return;
        }
        Order order = orderRepository.findById(event.orderId()).orElse(null);
        if (order == null) {
            log.warn("Payment-failed email skipped; order not found orderId={}", event.orderId());
            return;
        }
        OrderCustomerDetails details = order.getCustomerDetails();
        if (details == null || details.getEmail() == null || details.getEmail().isBlank()) {
            log.warn("Payment-failed email skipped; no email on orderId={}", event.orderId());
            return;
        }
        orderConfirmationEmailService.sendPaymentFailed(details.getEmail(), order.getId());
    }
}
