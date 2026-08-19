package backend.service.payment;

import java.math.BigDecimal;
import java.math.BigInteger;

/**
 * Stripe PaymentIntent operations used at checkout. Implementations must not
 * accept or log card PAN, expiry, or CVC.
 */
public interface StripePaymentClient {

    /**
     * Creates a PaymentIntent for the order total.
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
}
