package backend.messaging;

import lombok.extern.slf4j.Slf4j;

/**
 * Used when {@code app.payments.queue.enabled=false} (unit tests, local without broker).
 */
@Slf4j
public class NoOpPaymentStatusPublisher implements PaymentStatusPublisher {

    @Override
    public void publish(PaymentStatusMessage message) {
        log.info("Payment queue disabled; skip publish [eventId={}, orderId={}, paymentIntentId={}, status={}]",
                message.eventId(), message.orderId(), message.paymentIntentId(), message.status());
    }
}
