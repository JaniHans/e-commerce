package backend.messaging;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Logs payment-status messages that landed on the dead-letter queue.
 * Does not retry; operators inspect RabbitMQ management UI.
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "app.payments.queue", name = "enabled", havingValue = "true")
public class PaymentStatusDlqListener {

    @RabbitListener(queues = "${app.payments.queue.dlq}")
    public void onDeadLetter(PaymentStatusMessage message) {
        log.error("Payment status dead-lettered [eventId={}, orderId={}, paymentIntentId={}, status={}]",
                message.eventId(), message.orderId(), message.paymentIntentId(), message.status());
    }
}
