package backend.service.orderemail;

import backend.entity.Order;
import backend.entity.OrderCustomerDetails;
import backend.event.OrderPlacedEvent;
import backend.repository.OrderRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends confirmation mail after payment is committed as succeeded.
 * <p>
 * Loads contact details from the database so the event never carries email or
 * address. Mail failure is swallowed by the SMTP implementation.
 * </p>
 */
@Slf4j
@Component
public class OrderConfirmationEmailListener {

    static final String ORDER_PAID = "paid";

    private final OrderRepository orderRepository;
    private final OrderConfirmationEmailService orderConfirmationEmailService;

    public OrderConfirmationEmailListener(
            OrderRepository orderRepository,
            OrderConfirmationEmailService orderConfirmationEmailService) {
        this.orderRepository = orderRepository;
        this.orderConfirmationEmailService = orderConfirmationEmailService;
    }

    /**
     * @param event paid-order event published after Stripe retrieve succeeds
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onOrderPaid(OrderPlacedEvent event) {
        if (!ORDER_PAID.equals(event.status())) {
            return;
        }
        Order order = orderRepository.findById(event.orderId()).orElse(null);
        if (order == null) {
            log.warn("Order confirmation skipped; order not found orderId={}", event.orderId());
            return;
        }
        OrderCustomerDetails details = order.getCustomerDetails();
        if (details == null || details.getEmail() == null || details.getEmail().isBlank()) {
            log.warn("Order confirmation skipped; no email on orderId={}", event.orderId());
            return;
        }
        orderConfirmationEmailService.sendOrderConfirmation(details.getEmail(), order.getId());
    }
}
