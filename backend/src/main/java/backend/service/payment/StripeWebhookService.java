package backend.service.payment;

import backend.entity.ProcessedStripeEvent;
import backend.exception.InvalidStripeWebhookException;
import backend.messaging.AfterCommitPaymentStatus;
import backend.messaging.PaymentStatusMessage;
import backend.messaging.PaymentStatusPublisher;
import backend.repository.ProcessedStripeEventRepository;
import com.stripe.exception.EventDataObjectDeserializationException;
import com.stripe.model.Event;
import com.stripe.model.EventDataObjectDeserializer;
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
 * Verifies Stripe webhooks, applies settlement, records event ids, and publishes status.
 * <p>
 * Settlement runs in this request so a disabled or failed queue cannot leave stock held
 * after Stripe already accepted the event (HTTP 200).
 * </p>
 */
@Slf4j
@Service
public class StripeWebhookService {

    static final String PAYMENT_INTENT_SUCCEEDED = "payment_intent.succeeded";
    static final String PAYMENT_INTENT_FAILED = "payment_intent.payment_failed";
    static final String PAYMENT_INTENT_CANCELED = "payment_intent.canceled";
    static final String CHARGE_REFUNDED = "charge.refunded";
    static final String REFUND_UPDATED = "refund.updated";
    static final String REFUND_CREATED = "refund.created";

    private final StripeWebhookVerifier stripeWebhookVerifier;
    private final ProcessedStripeEventRepository processedStripeEventRepository;
    private final PaymentStatusPublisher paymentStatusPublisher;
    private final OrderPaymentSettlementService orderPaymentSettlementService;
    private final StripePaymentClient stripePaymentClient;

    public StripeWebhookService(
            StripeWebhookVerifier stripeWebhookVerifier,
            ProcessedStripeEventRepository processedStripeEventRepository,
            PaymentStatusPublisher paymentStatusPublisher,
            OrderPaymentSettlementService orderPaymentSettlementService,
            StripePaymentClient stripePaymentClient) {
        this.stripeWebhookVerifier = stripeWebhookVerifier;
        this.processedStripeEventRepository = processedStripeEventRepository;
        this.paymentStatusPublisher = paymentStatusPublisher;
        this.orderPaymentSettlementService = orderPaymentSettlementService;
        this.stripePaymentClient = stripePaymentClient;
    }

    /**
     * @param payload   raw JSON body (never logged)
     * @param signature Stripe-Signature header
     * @return {@code true} if this event was newly persisted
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
        OrderPaymentSettlementService.Outcome outcome = orderPaymentSettlementService.settle(message.get());
        if (!persistEvent(event)) {
            log.info("Stripe webhook duplicate [eventId={}, type={}]", event.getId(), event.getType());
            return false;
        }
        if (outcome.isApplied()) {
            AfterCommitPaymentStatus.publish(paymentStatusPublisher, message.get());
        }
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
        String type = event.getType();
        if (isPaymentIntent(type)) {
            PaymentIntent paymentIntent = paymentIntent(event);
            String status = statusFor(type);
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
        if (isRefund(type)) {
            return refundMessage(event);
        }
        return Optional.empty();
    }

    private Optional<PaymentStatusMessage> refundMessage(Event event) {
        StripeObject stripeObject = dataObject(event);
        BigInteger orderId = null;
        String paymentIntentId = null;
        if (stripeObject instanceof com.stripe.model.Refund refund) {
            if (refund.getStatus() != null && !"succeeded".equals(refund.getStatus())) {
                return Optional.empty();
            }
            paymentIntentId = refund.getPaymentIntent();
            Map<String, String> metadata = refund.getMetadata();
            String raw = metadata == null ? null : metadata.get(StripePaymentClientImpl.METADATA_ORDER_ID);
            if (raw != null && !raw.isBlank()) {
                try {
                    orderId = new BigInteger(raw);
                } catch (NumberFormatException ignored) {
                    orderId = null;
                }
            }
        } else if (stripeObject instanceof com.stripe.model.Charge charge) {
            paymentIntentId = charge.getPaymentIntent();
        } else {
            return Optional.empty();
        }
        if (orderId == null && paymentIntentId != null && !paymentIntentId.isBlank()) {
            orderId = stripePaymentClient.orderIdFromPaymentIntent(paymentIntentId);
        }
        if (orderId == null) {
            log.info("Stripe refund webhook missing orderId [eventId={}, type={}]", event.getId(), event.getType());
            return Optional.empty();
        }
        return Optional.of(new PaymentStatusMessage(
                event.getId(),
                orderId,
                paymentIntentId,
                PaymentStatusMessage.REFUNDED,
                null
        ));
    }

    private static String statusFor(String eventType) {
        if (PAYMENT_INTENT_SUCCEEDED.equals(eventType)) {
            return PaymentStatusMessage.SUCCEEDED;
        }
        if (PAYMENT_INTENT_CANCELED.equals(eventType)) {
            return PaymentStatusMessage.CANCELED;
        }
        return PaymentStatusMessage.FAILED;
    }

    private static boolean isPaymentIntent(String type) {
        return PAYMENT_INTENT_SUCCEEDED.equals(type)
                || PAYMENT_INTENT_FAILED.equals(type)
                || PAYMENT_INTENT_CANCELED.equals(type);
    }

    private static boolean isRefund(String type) {
        return CHARGE_REFUNDED.equals(type)
                || REFUND_UPDATED.equals(type)
                || REFUND_CREATED.equals(type);
    }

    private static PaymentIntent paymentIntent(Event event) {
        StripeObject stripeObject = dataObject(event);
        if (stripeObject instanceof PaymentIntent paymentIntent) {
            return paymentIntent;
        }
        throw new IllegalStateException("Webhook event is not a PaymentIntent");
    }

    private static StripeObject dataObject(Event event) {
        EventDataObjectDeserializer deserializer = event.getDataObjectDeserializer();
        return deserializer.getObject()
                .orElseGet(() -> deserializeUnsafe(deserializer));
    }

    /**
     * Stripe snapshots can fail typed deserialization when the API version differs.
     * Signature is already verified; a 500 here lets Stripe retry instead of a 400.
     */
    private static StripeObject deserializeUnsafe(EventDataObjectDeserializer deserializer) {
        try {
            return deserializer.deserializeUnsafe();
        } catch (EventDataObjectDeserializationException exception) {
            throw new IllegalStateException("Webhook event has no data object", exception);
        }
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
