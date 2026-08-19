package backend.messaging;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Publishes payment status after the surrounding database transaction commits.
 * Without an active synchronization (unit tests) the message is published immediately.
 */
public final class AfterCommitPaymentStatus {

    private AfterCommitPaymentStatus() {
    }

    /**
     * @param publisher queue or no-op publisher
     * @param message   payload without PII
     */
    public static void publish(PaymentStatusPublisher publisher, PaymentStatusMessage message) {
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
