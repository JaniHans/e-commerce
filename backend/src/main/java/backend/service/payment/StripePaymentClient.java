package backend.service.payment;

import java.math.BigDecimal;
import java.math.BigInteger;

/**
 * Stripe PaymentIntent operations used at checkout. Implementations must not
 * accept or log card PAN, expiry, or CVC.
 */
public interface StripePaymentClient {

    /**
     * Creates a card-only PaymentIntent for the order total.
     * Uses {@code payment_method_types=card} so Stripe.js Elements with the same
     * types can confirm it. Klarna, Satispay, Bancontact and other Dashboard methods
     * are excluded.
     *
     * @param orderId persisted order id (Stripe metadata + idempotency key)
     * @param amount  major currency units (e.g. 23.90 EUR)
     * @return id, client secret, and Stripe status
     */
    StripePaymentIntent createPaymentIntent(BigInteger orderId, BigDecimal amount);

    /**
     * Retrieves the PaymentIntent. Source of truth for payment status.
     *
     * @param paymentIntentId Stripe {@code pi_...} id stored on {@code payment.provider_reference}
     * @return id and status; {@code clientSecret} may be null on retrieve
     */
    StripePaymentIntent retrievePaymentIntent(String paymentIntentId);

    /**
     * Cancels a PaymentIntent that is not already succeeded or canceled.
     *
     * @param paymentIntentId Stripe {@code pi_...} id
     */
    void cancelPaymentIntent(String paymentIntentId);

    /**
     * Refunds a succeeded PaymentIntent. Idempotent per {@code idempotencyKey}.
     *
     * @param paymentIntentId Stripe {@code pi_...} id
     * @param orderId         shop order id stored on refund metadata
     * @param idempotencyKey  Stripe idempotency key
     */
    void createRefund(String paymentIntentId, BigInteger orderId, String idempotencyKey);

    /**
     * Reads {@code metadata.orderId} from a PaymentIntent.
     *
     * @param paymentIntentId Stripe {@code pi_...} id
     * @return order id when present
     */
    BigInteger orderIdFromPaymentIntent(String paymentIntentId);
}
