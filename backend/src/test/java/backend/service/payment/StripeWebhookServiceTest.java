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

    @InjectMocks
    private StripeWebhookService stripeWebhookService;

    @Test
    void invalidSignatureIsRejected() {
        when(stripeWebhookVerifier.verify(any(), any()))
                .thenThrow(new InvalidStripeWebhookException("Invalid Stripe webhook signature"));

        assertThatThrownBy(() -> stripeWebhookService.handle("{}", "bad"))
                .isInstanceOf(InvalidStripeWebhookException.class);
        verify(paymentStatusPublisher, never()).publish(any());
    }

    @Test
    void validSucceededEventIsPersistedAndPublished() {
        Event event = event("evt_1", StripeWebhookService.PAYMENT_INTENT_SUCCEEDED, paymentIntent("42", null));
        when(stripeWebhookVerifier.verify("payload", "sig")).thenReturn(event);
        when(processedStripeEventRepository.findByEventId("evt_1")).thenReturn(Optional.empty());
        when(processedStripeEventRepository.saveAndFlush(any(ProcessedStripeEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        boolean published = stripeWebhookService.handle("payload", "sig");

        assertThat(published).isTrue();
        ArgumentCaptor<PaymentStatusMessage> captor = ArgumentCaptor.forClass(PaymentStatusMessage.class);
        verify(paymentStatusPublisher).publish(captor.capture());
        assertThat(captor.getValue().orderId()).isEqualByComparingTo(BigInteger.valueOf(42));
        assertThat(captor.getValue().status()).isEqualTo(PaymentStatusMessage.SUCCEEDED);
    }

    @Test
    void duplicateEventDoesNotPublishAgain() {
        Event event = event("evt_dup", StripeWebhookService.PAYMENT_INTENT_FAILED, paymentIntent("7", "insufficient_funds"));
        when(stripeWebhookVerifier.verify("payload", "sig")).thenReturn(event);
        when(processedStripeEventRepository.findByEventId("evt_dup")).thenReturn(Optional.of(new ProcessedStripeEvent()));

        boolean published = stripeWebhookService.handle("payload", "sig");

        assertThat(published).isFalse();
        verify(paymentStatusPublisher, never()).publish(any());
    }

    private static Event event(String id, String type, PaymentIntent paymentIntent) {
        Event event = Mockito.mock(Event.class);
        EventDataObjectDeserializer deserializer = Mockito.mock(EventDataObjectDeserializer.class);
        when(event.getId()).thenReturn(id);
        when(event.getType()).thenReturn(type);
        when(event.getDataObjectDeserializer()).thenReturn(deserializer);
        when(deserializer.getObject()).thenReturn(Optional.of(paymentIntent));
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
