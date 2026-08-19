package backend.service.payment;

import backend.config.StripeProperties;
import backend.exception.InvalidStripeWebhookException;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import com.stripe.net.Webhook;
import org.springframework.stereotype.Component;

/**
 * Stripe SDK signature check using {@code app.stripe.webhook-secret}.
 */
@Component
public class StripeWebhookVerifierImpl implements StripeWebhookVerifier {

    private final StripeProperties stripeProperties;

    public StripeWebhookVerifierImpl(StripeProperties stripeProperties) {
        this.stripeProperties = stripeProperties;
    }

    @Override
    public Event verify(String payload, String signature) {
        if (signature == null || signature.isBlank()) {
            throw new InvalidStripeWebhookException("Missing Stripe-Signature header");
        }
        try {
            return Webhook.constructEvent(payload, signature, stripeProperties.getWebhookSecret());
        } catch (SignatureVerificationException exception) {
            throw new InvalidStripeWebhookException("Invalid Stripe webhook signature", exception);
        }
    }
}
