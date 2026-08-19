package backend.messaging;

import java.math.BigInteger;

/**
 * Payment status payload published after a verified Stripe event or confirm.
 * <p>
 * Contains no card data, email, or address.
 * </p>
 *
 * @param eventId          Stripe event id, or a confirm-path correlator
 * @param orderId          shop order id
 * @param paymentIntentId  Stripe PaymentIntent id
 * @param status           {@code succeeded}, {@code failed} (retryable decline), or {@code canceled}
 * @param failureCode      mapped decline code, or {@code null} on success
 */
public record PaymentStatusMessage(
        String eventId,
        BigInteger orderId,
        String paymentIntentId,
        String status,
        String failureCode
) {
    public static final String SUCCEEDED = "succeeded";
    public static final String FAILED = "failed";
    public static final String CANCELED = "canceled";
}
