package backend.messaging;

import backend.service.order.AdminOrderCommandService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Consumes order status updates and applies them idempotently.
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "app.payments.queue", name = "enabled", havingValue = "true")
public class OrderStatusConsumer {

    private final AdminOrderCommandService adminOrderCommandService;

    public OrderStatusConsumer(AdminOrderCommandService adminOrderCommandService) {
        this.adminOrderCommandService = adminOrderCommandService;
    }

    @RabbitListener(queues = "${app.payments.queue.order-queue-name}")
    public void onMessage(OrderStatusMessage message) {
        log.info("Consumed order status [eventId={}, orderId={}, status={}]",
                message.eventId(), message.orderId(), message.status());
        try {
            adminOrderCommandService.applyQueuedStatus(message);
        } catch (RuntimeException exception) {
            log.error("Order status consume failed [eventId={}, orderId={}]",
                    message.eventId(), message.orderId(), exception);
            throw exception;
        }
    }
}
