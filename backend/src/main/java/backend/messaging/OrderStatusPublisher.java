package backend.messaging;

/**
 * Publishes order status updates for asynchronous consumers.
 */
public interface OrderStatusPublisher {

    /**
     * @param message payload without PII
     */
    void publish(OrderStatusMessage message);
}
