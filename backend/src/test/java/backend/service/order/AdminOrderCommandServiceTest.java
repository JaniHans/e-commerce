package backend.service.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.dto.order.AdminOrderPatchRequest;
import backend.entity.Order;
import backend.exception.OrderStatusConflictException;
import backend.messaging.OrderStatusMessage;
import backend.messaging.OrderStatusPublisher;
import backend.repository.OrderRepository;
import backend.repository.OrderStatusEventRepository;
import backend.service.checkout.CheckoutOrderFactory;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AdminOrderCommandServiceTest {

    private static final BigInteger ORDER_ID = BigInteger.TEN;

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private OrderStatusEventRepository orderStatusEventRepository;
    @Mock
    private OrderCancellationService orderCancellationService;
    @Mock
    private OrderStatusPublisher orderStatusPublisher;

    private AdminOrderCommandService adminOrderCommandService;

    @BeforeEach
    void setUp() {
        adminOrderCommandService = new AdminOrderCommandService(
                orderRepository,
                orderStatusEventRepository,
                orderCancellationService,
                orderStatusPublisher);
    }

    @Test
    void shipPaidOrderPublishesStatus() {
        Order paid = order(CheckoutOrderFactory.ORDER_PAID);
        when(orderRepository.findByIdForUpdate(ORDER_ID)).thenReturn(Optional.of(paid));
        when(orderRepository.findWithDetailGraphById(ORDER_ID)).thenReturn(Optional.of(paid));
        when(orderStatusEventRepository.findByOrder_IdOrderByOccurredAtAscIdAsc(ORDER_ID)).thenReturn(List.of());

        adminOrderCommandService.patch(ORDER_ID, new AdminOrderPatchRequest("shipped", "TRACK-1", "1-3 days"));

        assertThat(paid.getStatus()).isEqualTo(CheckoutOrderFactory.ORDER_SHIPPED);
        assertThat(paid.getTrackingNumber()).isEqualTo("TRACK-1");
        assertThat(paid.getEstimatedDeliveryWindow()).isEqualTo("1-3 days");
        ArgumentCaptor<OrderStatusMessage> captor = ArgumentCaptor.forClass(OrderStatusMessage.class);
        verify(orderStatusPublisher).publish(captor.capture());
        assertThat(captor.getValue().status()).isEqualTo("shipped");
    }

    @Test
    void shipPaidOrderWithoutDeliveryWindowIsRejected() {
        when(orderRepository.findByIdForUpdate(ORDER_ID))
                .thenReturn(Optional.of(order(CheckoutOrderFactory.ORDER_PAID)));

        assertThatThrownBy(() -> adminOrderCommandService.patch(
                        ORDER_ID, new AdminOrderPatchRequest("shipped", "TRACK-1", null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Delivery window");
    }

    @Test
    void deliverFromPaidIsConflict() {
        when(orderRepository.findByIdForUpdate(ORDER_ID))
                .thenReturn(Optional.of(order(CheckoutOrderFactory.ORDER_PAID)));

        assertThatThrownBy(() -> adminOrderCommandService.patch(
                        ORDER_ID, new AdminOrderPatchRequest("delivered", null, null)))
                .isInstanceOf(OrderStatusConflictException.class);
    }

    @Test
    void queuedStatusNoOpWhenAlreadyAtTarget() {
        Order shipped = order(CheckoutOrderFactory.ORDER_SHIPPED);
        when(orderRepository.findByIdForUpdate(ORDER_ID)).thenReturn(Optional.of(shipped));

        adminOrderCommandService.applyQueuedStatus(new OrderStatusMessage(
                "evt", ORDER_ID, CheckoutOrderFactory.ORDER_SHIPPED, "ADMIN", "TRACK-1"));

        assertThat(shipped.getStatus()).isEqualTo(CheckoutOrderFactory.ORDER_SHIPPED);
    }

    private static Order order(String status) {
        Order order = new Order();
        order.setId(ORDER_ID);
        order.setStatus(status);
        order.setCreatedAt(Instant.parse("2026-08-16T12:00:00Z"));
        order.setUpdatedAt(Instant.parse("2026-08-16T12:10:00Z"));
        order.setShippingAmount(new BigDecimal("4.90"));
        return order;
    }
}
