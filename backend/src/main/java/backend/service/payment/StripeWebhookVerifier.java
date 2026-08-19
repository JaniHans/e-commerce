package backend.service.payment;

import com.stripe.model.Event;

/**
 * Verifies Stripe webhook signatures. Implementations must not log the payload.
 */
public interface StripeWebhookVerifier {

    /**
     * @param payload   raw request body
     * @param signature {@code Stripe-Signature} header
     * @return verified Stripe event
     */
    Event verify(String payload, String signature);
}
