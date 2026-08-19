package backend.service.payment;

import backend.entity.ProcessedStripeEvent;
import backend.exception.InvalidStripeWebhookException;
import backend.messaging.PaymentStatusMessage;
import backend.messaging.PaymentStatusPublisher;
import backend.repository.ProcessedStripeEventRepository;
import com.stripe.model.Event;
import com.stripe.model.PaymentIntent;
import com.stripe.model.StripeObject;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

/**
 * Verifies Stripe webhooks, records event ids, and publishes payment status.
 * Does not apply settlement — that is the consumer's job (and confirm's shared service).
 */
@Slf4j
@Service
public class StripeWebhookService {

    static final String PAYMENT_INTENT_SUCCEEDED = "payment_intent.succeeded";
    static final String PAYMENT_INTENT_FAILED = "payment_intent.payment_failed";
    static final String PAYMENT_INTENT_CANCELED = "payment_intent.canceled";

    private final StripeWebhookVerifier stripeWebhookVerifier;
    private final ProcessedStripeEventRepository processedStripeEventRepository;
    private final PaymentStatusPublisher paymentStatusPublisher;

    public StripeWebhookService(
            StripeWebhookVerifier stripeWebhookVerifier,
            ProcessedStripeEventRepository processedStripeEventRepository,
            PaymentStatusPublisher paymentStatusPublisher) {
        this.stripeWebhookVerifier = stripeWebhookVerifier;
        this.processedStripeEventRepository = processedStripeEventRepository;
        this.paymentStatusPublisher = paymentStatusPublisher;
    }

    /**
     * @param payload   raw JSON body (never logged)
     * @param signature Stripe-Signature header
     * @return {@code true} if this event was newly persisted and published
     */
    @Transactional
    public boolean handle(String payload, String signature) {
        Event event = stripeWebhookVerifier.verify(payload, signature);
        log.info("Stripe webhook received [eventId={}, type={}]", event.getId(), event.getType());
        Optional<PaymentStatusMessage> message = toMessage(event);
        if (message.isEmpty()) {
            log.info("Stripe webhook ignored [eventId={}, type={}]", event.getId(), event.getType());
            return false;
        }
        if (!persistEvent(event)) {
            log.info("Stripe webhook duplicate [eventId={}, type={}]", event.getId(), event.getType());
            return false;
        }
        paymentStatusPublisher.publish(message.get());
        return true;
    }

    private boolean persistEvent(Event event) {
        if (processedStripeEventRepository.findByEventId(event.getId()).isPresent()) {
            return false;
        }
        ProcessedStripeEvent processed = new ProcessedStripeEvent();
        processed.setEventId(event.getId());
        processed.setEventType(event.getType());
        processed.setProcessedAt(Instant.now());
        try {
            processedStripeEventRepository.saveAndFlush(processed);
            return true;
        } catch (DataIntegrityViolationException duplicate) {
            return false;
        }
    }

    Optional<PaymentStatusMessage> toMessage(Event event) {
        if (!isHandled(event.getType())) {
            return Optional.empty();
        }
        PaymentIntent paymentIntent = paymentIntent(event);
        String status = PAYMENT_INTENT_SUCCEEDED.equals(event.getType())
                ? PaymentStatusMessage.SUCCEEDED
                : PaymentStatusMessage.FAILED;
        String failureCode = PaymentStatusMessage.SUCCEEDED.equals(status)
                ? null
                : PaymentDeclineMapper.toCode(StripePaymentClientImpl.declineCode(paymentIntent));
        return Optional.of(new PaymentStatusMessage(
                event.getId(),
                orderId(paymentIntent),
                paymentIntent.getId(),
                status,
                failureCode
        ));
    }

    private static boolean isHandled(String type) {
        return PAYMENT_INTENT_SUCCEEDED.equals(type)
                || PAYMENT_INTENT_FAILED.equals(type)
                || PAYMENT_INTENT_CANCELED.equals(type);
    }

    private static PaymentIntent paymentIntent(Event event) {
        StripeObject stripeObject = event.getDataObjectDeserializer().getObject()
                .orElseThrow(() -> new InvalidStripeWebhookException("Webhook event has no data object"));
        if (stripeObject instanceof PaymentIntent paymentIntent) {
            return paymentIntent;
        }
        throw new InvalidStripeWebhookException("Webhook event is not a PaymentIntent");
    }

    private static BigInteger orderId(PaymentIntent paymentIntent) {
        Map<String, String> metadata = paymentIntent.getMetadata();
        String raw = metadata == null ? null : metadata.get(StripePaymentClientImpl.METADATA_ORDER_ID);
        if (raw == null || raw.isBlank()) {
            throw new InvalidStripeWebhookException("PaymentIntent metadata is missing orderId");
        }
        try {
            return new BigInteger(raw);
        } catch (NumberFormatException exception) {
            throw new InvalidStripeWebhookException("PaymentIntent metadata orderId is invalid");
        }
    }
}
