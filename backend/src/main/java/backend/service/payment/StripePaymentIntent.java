package backend.service.payment;

/**
 * Stripe PaymentIntent fields this shop is allowed to persist or return.
 * <p>
 * {@code clientSecret} is returned to the browser once and is never stored.
 * Card PAN/expiry/CVC are never present on this type.
 * </p>
 *
 * @param id           PaymentIntent id ({@code pi_...})
 * @param clientSecret one-time secret for Stripe.js {@code confirmPayment}
 * @param status       Stripe status string (e.g. {@code requires_payment_method}, {@code succeeded})
 * @param declineCode  Stripe {@code last_payment_error.decline_code}, or {@code null}
 */
public record StripePaymentIntent(String id, String clientSecret, String status, String declineCode) {

    public StripePaymentIntent(String id, String clientSecret, String status) {
        this(id, clientSecret, status, null);
    }
}
