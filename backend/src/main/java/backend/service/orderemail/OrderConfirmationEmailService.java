package backend.service.orderemail;

import java.math.BigInteger;

/**
 * Sends the shopper an order confirmation after payment succeeds.
 */
public interface OrderConfirmationEmailService {

    /**
     * @param email   recipient from the order contact snapshot
     * @param orderId placed order id (no PII besides the address already known)
     */
    void sendOrderConfirmation(String email, BigInteger orderId);
}
