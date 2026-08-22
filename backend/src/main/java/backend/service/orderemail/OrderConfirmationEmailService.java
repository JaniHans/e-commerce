package backend.service.orderemail;

import java.math.BigInteger;

/**
 * Sends the shopper an order confirmation after payment succeeds, and a notice after payment fails.
 */
public interface OrderConfirmationEmailService {

    /**
     * @param email   recipient from the order contact snapshot
     * @param orderId placed order id (no PII besides the address already known)
     */
    void sendOrderConfirmation(String email, BigInteger orderId);

    /**
     * @param email   recipient from the order contact snapshot
     * @param orderId cancelled order id
     */
    void sendPaymentFailed(String email, BigInteger orderId);

    /**
     * @param email   recipient from the order contact snapshot
     * @param orderId refunded order id
     */
    void sendRefundConfirmation(String email, BigInteger orderId);
}
