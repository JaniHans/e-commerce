package backend.service.orderemail;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.entity.Order;
import backend.entity.OrderCustomerDetails;
import backend.event.OrderRefundedEvent;
import backend.repository.OrderRepository;
import java.math.BigInteger;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrderRefundedEmailListenerTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private OrderConfirmationEmailService orderConfirmationEmailService;

    @InjectMocks
    private OrderRefundedEmailListener listener;

    @Test
    void sendsRefundEmailWhenOrderIsCancelled() {
        Order order = new Order();
        order.setId(BigInteger.TEN);
        OrderCustomerDetails details = new OrderCustomerDetails();
        details.setEmail("guest@example.test");
        order.setCustomerDetails(details);
        when(orderRepository.findById(BigInteger.TEN)).thenReturn(Optional.of(order));

        listener.onOrderRefunded(new OrderRefundedEvent(BigInteger.TEN, "cancelled"));

        verify(orderConfirmationEmailService).sendRefundConfirmation("guest@example.test", BigInteger.TEN);
    }

    @Test
    void skipsPaidOrders() {
        listener.onOrderRefunded(new OrderRefundedEvent(BigInteger.ONE, "paid"));

        verify(orderRepository, never()).findById(org.mockito.ArgumentMatchers.any());
        verify(orderConfirmationEmailService, never()).sendRefundConfirmation(
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }
}
