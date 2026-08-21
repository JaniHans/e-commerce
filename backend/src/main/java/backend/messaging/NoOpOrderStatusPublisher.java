package backend.messaging;

import lombok.extern.slf4j.Slf4j;

/**
 * Used when {@code app.payments.queue.enabled} is false.
 */
@Slf4j
public class NoOpOrderStatusPublisher implements OrderStatusPublisher {

    @Override
    public void publish(OrderStatusMessage message) {
        log.info("Order queue disabled; skip publish [eventId={}, orderId={}, status={}]",
                message.eventId(), message.orderId(), message.status());
    }
}
