package backend.messaging;

import backend.config.PaymentQueueProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

/**
 * Publishes {@link PaymentStatusMessage} to the payments exchange.
 */
@Slf4j
public class RabbitPaymentStatusPublisher implements PaymentStatusPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final PaymentQueueProperties properties;

    public RabbitPaymentStatusPublisher(RabbitTemplate rabbitTemplate, PaymentQueueProperties properties) {
        this.rabbitTemplate = rabbitTemplate;
        this.properties = properties;
    }

    @Override
    public void publish(PaymentStatusMessage message) {
        rabbitTemplate.convertAndSend(properties.getExchange(), properties.getRoutingKey(), message);
        log.info("Published payment status [eventId={}, orderId={}, paymentIntentId={}, status={}]",
                message.eventId(), message.orderId(), message.paymentIntentId(), message.status());
    }
}
