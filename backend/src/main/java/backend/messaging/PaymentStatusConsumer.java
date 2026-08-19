package backend.messaging;

import backend.config.PaymentQueueProperties;
import backend.service.payment.OrderPaymentSettlementService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Consumes payment status and applies idempotent settlement.
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "app.payments.queue", name = "enabled", havingValue = "true")
public class PaymentStatusConsumer {

    private final OrderPaymentSettlementService orderPaymentSettlementService;

    public PaymentStatusConsumer(OrderPaymentSettlementService orderPaymentSettlementService) {
        this.orderPaymentSettlementService = orderPaymentSettlementService;
    }

    @RabbitListener(queues = "${app.payments.queue.queue-name}")
    public void onMessage(PaymentStatusMessage message) {
        log.info("Consumed payment status [eventId={}, orderId={}, paymentIntentId={}, status={}]",
                message.eventId(), message.orderId(), message.paymentIntentId(), message.status());
        try {
            orderPaymentSettlementService.settle(message);
        } catch (RuntimeException exception) {
            log.error("Payment status consume failed [eventId={}, orderId={}, paymentIntentId={}]",
                    message.eventId(), message.orderId(), message.paymentIntentId(), exception);
            throw exception;
        }
    }
}
