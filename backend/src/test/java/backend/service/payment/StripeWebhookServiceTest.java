package backend.service.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.entity.ProcessedStripeEvent;
import backend.exception.InvalidStripeWebhookException;
import backend.messaging.PaymentStatusMessage;
import backend.messaging.PaymentStatusPublisher;
import backend.repository.ProcessedStripeEventRepository;
import com.stripe.exception.EventDataObjectDeserializationException;
import com.stripe.model.Event;
import com.stripe.model.EventDataObjectDeserializer;
import com.stripe.model.PaymentIntent;
import java.math.BigInteger;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class StripeWebhookServiceTest {

    @Mock
    private StripeWebhookVerifier stripeWebhookVerifier;
    @Mock
    private ProcessedStripeEventRepository processedStripeEventRepository;
    @Mock
    private PaymentStatusPublisher paymentStatusPublisher;
    @Mock
    private OrderPaymentSettlementService orderPaymentSettlementService;

    @Mock
    private StripePaymentClient stripePaymentClient;

    @InjectMocks
    private StripeWebhookService stripeWebhookService;

    @Test
    void invalidSignatureIsRejected() {
        when(stripeWebhookVerifier.verify(any(), any()))
                .thenThrow(new InvalidStripeWebhookException("Invalid Stripe webhook signature"));

        assertThatThrownBy(() -> stripeWebhookService.handle("{}", "bad"))
                .isInstanceOf(InvalidStripeWebhookException.class);
        verify(paymentStatusPublisher, never()).publish(any());
        verify(orderPaymentSettlementService, never()).settle(any());
    }

    @Test
    void validSucceededEventIsSettledPersistedAndPublished() {
        Event event = event("evt_1", StripeWebhookService.PAYMENT_INTENT_SUCCEEDED, paymentIntent("42", null), true);
        when(stripeWebhookVerifier.verify("payload", "sig")).thenReturn(event);
        when(processedStripeEventRepository.findByEventId("evt_1")).thenReturn(Optional.empty());
        when(processedStripeEventRepository.saveAndFlush(any(ProcessedStripeEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(orderPaymentSettlementService.settle(any(PaymentStatusMessage.class)))
                .thenReturn(OrderPaymentSettlementService.Outcome.APPLIED_PAID);

        boolean published = stripeWebhookService.handle("payload", "sig");

        assertThat(published).isTrue();
        ArgumentCaptor<PaymentStatusMessage> captor = ArgumentCaptor.forClass(PaymentStatusMessage.class);
        verify(orderPaymentSettlementService).settle(captor.capture());
        verify(paymentStatusPublisher).publish(captor.getValue());
        assertThat(captor.getValue().orderId()).isEqualByComparingTo(BigInteger.valueOf(42));
        assertThat(captor.getValue().status()).isEqualTo(PaymentStatusMessage.SUCCEEDED);
    }

    @Test
    void alreadyTerminalSettlementDoesNotPublish() {
        Event event = event("evt_done", StripeWebhookService.PAYMENT_INTENT_SUCCEEDED, paymentIntent("42", null), true);
        when(stripeWebhookVerifier.verify("payload", "sig")).thenReturn(event);
        when(processedStripeEventRepository.findByEventId("evt_done")).thenReturn(Optional.empty());
        when(processedStripeEventRepository.saveAndFlush(any(ProcessedStripeEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(orderPaymentSettlementService.settle(any(PaymentStatusMessage.class)))
                .thenReturn(OrderPaymentSettlementService.Outcome.ALREADY_TERMINAL);

        boolean published = stripeWebhookService.handle("payload", "sig");

        assertThat(published).isTrue();
        verify(orderPaymentSettlementService).settle(any(PaymentStatusMessage.class));
        verify(paymentStatusPublisher, never()).publish(any());
    }

    @Test
    void duplicateEventStillSettlesButDoesNotPublishAgain() {
        Event event = event(
                "evt_dup", StripeWebhookService.PAYMENT_INTENT_FAILED, paymentIntent("7", "insufficient_funds"), true);
        when(stripeWebhookVerifier.verify("payload", "sig")).thenReturn(event);
        when(processedStripeEventRepository.findByEventId("evt_dup")).thenReturn(Optional.of(new ProcessedStripeEvent()));
        when(orderPaymentSettlementService.settle(any(PaymentStatusMessage.class)))
                .thenReturn(OrderPaymentSettlementService.Outcome.IGNORED_RETRYABLE);

        boolean published = stripeWebhookService.handle("payload", "sig");

        assertThat(published).isFalse();
        verify(orderPaymentSettlementService).settle(any(PaymentStatusMessage.class));
        verify(paymentStatusPublisher, never()).publish(any());
    }

    @Test
    void emptyTypedObjectFallsBackToUnsafeDeserialize() {
        Event event = event("evt_unsafe", StripeWebhookService.PAYMENT_INTENT_CANCELED, paymentIntent("9", null), false);
        when(stripeWebhookVerifier.verify("payload", "sig")).thenReturn(event);
        when(processedStripeEventRepository.findByEventId("evt_unsafe")).thenReturn(Optional.empty());
        when(processedStripeEventRepository.saveAndFlush(any(ProcessedStripeEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(orderPaymentSettlementService.settle(any(PaymentStatusMessage.class)))
                .thenReturn(OrderPaymentSettlementService.Outcome.APPLIED_PAID);

        boolean published = stripeWebhookService.handle("payload", "sig");

        assertThat(published).isTrue();
        ArgumentCaptor<PaymentStatusMessage> captor = ArgumentCaptor.forClass(PaymentStatusMessage.class);
        verify(orderPaymentSettlementService).settle(captor.capture());
        assertThat(captor.getValue().status()).isEqualTo(PaymentStatusMessage.CANCELED);
    }

    @Test
    void unsafeDeserializeFailureIsRetryableServerError() throws Exception {
        Event event = Mockito.mock(Event.class);
        EventDataObjectDeserializer deserializer = Mockito.mock(EventDataObjectDeserializer.class);
        when(event.getId()).thenReturn("evt_bad");
        when(event.getType()).thenReturn(StripeWebhookService.PAYMENT_INTENT_SUCCEEDED);
        when(event.getDataObjectDeserializer()).thenReturn(deserializer);
        when(deserializer.getObject()).thenReturn(Optional.empty());
        when(deserializer.deserializeUnsafe())
                .thenThrow(new EventDataObjectDeserializationException("no snapshot", "{}"));
        when(stripeWebhookVerifier.verify("payload", "sig")).thenReturn(event);

        assertThatThrownBy(() -> stripeWebhookService.handle("payload", "sig"))
                .isInstanceOf(IllegalStateException.class);
        verify(orderPaymentSettlementService, never()).settle(any());
    }

    @Test
    void succeededRefundEventIsSettledAsRefunded() {
        com.stripe.model.Refund refund = Mockito.mock(com.stripe.model.Refund.class);
        when(refund.getStatus()).thenReturn("succeeded");
        when(refund.getPaymentIntent()).thenReturn("pi_42");
        when(refund.getMetadata()).thenReturn(Map.of("orderId", "42"));
        Event event = event("evt_ref", StripeWebhookService.REFUND_UPDATED, refund, true);
        when(stripeWebhookVerifier.verify("payload", "sig")).thenReturn(event);
        when(processedStripeEventRepository.findByEventId("evt_ref")).thenReturn(Optional.empty());
        when(processedStripeEventRepository.saveAndFlush(any(ProcessedStripeEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(orderPaymentSettlementService.settle(any(PaymentStatusMessage.class)))
                .thenReturn(OrderPaymentSettlementService.Outcome.APPLIED_REFUNDED);

        boolean published = stripeWebhookService.handle("payload", "sig");

        assertThat(published).isTrue();
        ArgumentCaptor<PaymentStatusMessage> captor = ArgumentCaptor.forClass(PaymentStatusMessage.class);
        verify(orderPaymentSettlementService).settle(captor.capture());
        assertThat(captor.getValue().status()).isEqualTo(PaymentStatusMessage.REFUNDED);
        assertThat(captor.getValue().orderId()).isEqualByComparingTo(BigInteger.valueOf(42));
    }

    private static Event event(String id, String type, PaymentIntent paymentIntent, boolean typedObjectPresent) {
        return event(id, type, (com.stripe.model.StripeObject) paymentIntent, typedObjectPresent);
    }

    private static Event event(
            String id,
            String type,
            com.stripe.model.StripeObject stripeObject,
            boolean typedObjectPresent) {
        Event event = Mockito.mock(Event.class);
        EventDataObjectDeserializer deserializer = Mockito.mock(EventDataObjectDeserializer.class);
        when(event.getId()).thenReturn(id);
        when(event.getType()).thenReturn(type);
        when(event.getDataObjectDeserializer()).thenReturn(deserializer);
        if (typedObjectPresent) {
            when(deserializer.getObject()).thenReturn(Optional.of(stripeObject));
        } else {
            when(deserializer.getObject()).thenReturn(Optional.empty());
            try {
                when(deserializer.deserializeUnsafe()).thenReturn(stripeObject);
            } catch (EventDataObjectDeserializationException exception) {
                throw new IllegalStateException(exception);
            }
        }
        return event;
    }

    private static PaymentIntent paymentIntent(String orderId, String declineCode) {
        PaymentIntent paymentIntent = Mockito.mock(PaymentIntent.class);
        when(paymentIntent.getId()).thenReturn("pi_" + orderId);
        when(paymentIntent.getMetadata()).thenReturn(Map.of("orderId", orderId));
        if (declineCode != null) {
            com.stripe.model.StripeError error = new com.stripe.model.StripeError();
            error.setDeclineCode(declineCode);
            when(paymentIntent.getLastPaymentError()).thenReturn(error);
        }
        return paymentIntent;
    }
}
