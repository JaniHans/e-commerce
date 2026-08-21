package backend.messaging;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Logs order-status messages that landed on the dead-letter queue.
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "app.payments.queue", name = "enabled", havingValue = "true")
public class OrderStatusDlqListener {

    @RabbitListener(queues = "${app.payments.queue.order-dlq}")
    public void onDeadLetter(OrderStatusMessage message) {
        log.error("Order status dead-lettered [eventId={}, orderId={}, status={}]",
                message.eventId(), message.orderId(), message.status());
    }
}
