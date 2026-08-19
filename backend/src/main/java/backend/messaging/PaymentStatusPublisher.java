package backend.messaging;

/**
 * Publishes payment status for asynchronous settlement consumers.
 */
public interface PaymentStatusPublisher {

    /**
     * @param message queue payload without PII or card data
     */
    void publish(PaymentStatusMessage message);
}
