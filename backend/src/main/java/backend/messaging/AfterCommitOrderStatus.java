package backend.messaging;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Publishes order status after the surrounding database transaction commits.
 */
public final class AfterCommitOrderStatus {

    private AfterCommitOrderStatus() {
    }

    /**
     * @param publisher queue or no-op publisher
     * @param message   payload without PII
     */
    public static void publish(OrderStatusPublisher publisher, OrderStatusMessage message) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            publisher.publish(message);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                publisher.publish(message);
            }
        });
    }
}
