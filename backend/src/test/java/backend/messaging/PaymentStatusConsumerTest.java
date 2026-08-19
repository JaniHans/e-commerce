package backend.messaging;

import static org.mockito.Mockito.verify;

import backend.service.payment.OrderPaymentSettlementService;
import java.math.BigInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentStatusConsumerTest {

    @Mock
    private OrderPaymentSettlementService orderPaymentSettlementService;

    @InjectMocks
    private PaymentStatusConsumer consumer;

    @Test
    void consumeDelegatesToSettlement() {
        PaymentStatusMessage message = new PaymentStatusMessage(
                "evt_1", BigInteger.ONE, "pi_1", PaymentStatusMessage.SUCCEEDED, null);

        consumer.onMessage(message);

        verify(orderPaymentSettlementService).settle(message);
    }
}
