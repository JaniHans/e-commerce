package backend.messaging;

import backend.config.PaymentQueueProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

/**
 * Publishes {@link OrderStatusMessage} to the payments exchange with the order routing key.
 */
@Slf4j
public class RabbitOrderStatusPublisher implements OrderStatusPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final PaymentQueueProperties properties;

    public RabbitOrderStatusPublisher(RabbitTemplate rabbitTemplate, PaymentQueueProperties properties) {
        this.rabbitTemplate = rabbitTemplate;
        this.properties = properties;
    }

    @Override
    public void publish(OrderStatusMessage message) {
        rabbitTemplate.convertAndSend(properties.getExchange(), properties.getOrderRoutingKey(), message);
        log.info("Published order status [eventId={}, orderId={}, status={}]",
                message.eventId(), message.orderId(), message.status());
    }
}
