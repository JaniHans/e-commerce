package backend.service.orderemail;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.entity.Order;
import backend.entity.OrderCustomerDetails;
import backend.event.OrderPlacedEvent;
import backend.repository.OrderRepository;
import java.math.BigInteger;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrderConfirmationEmailListenerTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private OrderConfirmationEmailService orderConfirmationEmailService;

    @InjectMocks
    private OrderConfirmationEmailListener listener;

    @Test
    void sendsEmailWhenOrderIsPaid() {
        Order order = new Order();
        order.setId(BigInteger.TEN);
        OrderCustomerDetails details = new OrderCustomerDetails();
        details.setEmail("guest@example.test");
        order.setCustomerDetails(details);
        when(orderRepository.findById(BigInteger.TEN)).thenReturn(Optional.of(order));

        listener.onOrderPaid(new OrderPlacedEvent(BigInteger.TEN, "paid"));

        verify(orderConfirmationEmailService).sendOrderConfirmation("guest@example.test", BigInteger.TEN);
    }

    @Test
    void skipsPendingOrders() {
        listener.onOrderPaid(new OrderPlacedEvent(BigInteger.ONE, "pending"));

        verify(orderRepository, never()).findById(org.mockito.ArgumentMatchers.any());
        verify(orderConfirmationEmailService, never()).sendOrderConfirmation(
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }
}
