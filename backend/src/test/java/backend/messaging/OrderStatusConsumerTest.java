package backend.messaging;

import static org.mockito.Mockito.verify;

import backend.service.order.AdminOrderCommandService;
import java.math.BigInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrderStatusConsumerTest {

    @Mock
    private AdminOrderCommandService adminOrderCommandService;

    @InjectMocks
    private OrderStatusConsumer consumer;

    @Test
    void consumeDelegatesToCommandService() {
        OrderStatusMessage message = new OrderStatusMessage(
                "evt_1", BigInteger.ONE, "shipped", "ADMIN", "TRACK");

        consumer.onMessage(message);

        verify(adminOrderCommandService).applyQueuedStatus(message);
    }
}
