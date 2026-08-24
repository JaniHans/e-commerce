package backend.service.checkout;

import java.math.BigDecimal;
import java.math.BigInteger;

/**
 * Result of the stock-hold transaction that runs before Stripe HTTP.
 *
 * @param orderId             persisted pending order
 * @param total               amount charged on the PaymentIntent
 * @param guest               {@code true} when the order has no signed-in user
 * @param guestAccessToken    unhashed cookie token for guests; {@code null} for signed-in orders
 */
public record HeldCheckout(
        BigInteger orderId,
        BigDecimal total,
        boolean guest,
        String guestAccessToken) {
}
