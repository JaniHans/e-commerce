package backend.service.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.entity.Order;
import backend.entity.OrderItem;
import backend.entity.Payment;
import backend.entity.Product;
import backend.event.OrderPaymentFailedEvent;
import backend.event.OrderPlacedEvent;
import backend.messaging.PaymentStatusMessage;
import backend.repository.OrderRepository;
import backend.service.checkout.CheckoutOrderFactory;
import backend.service.inventory.InventoryStockService;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class OrderPaymentSettlementServiceTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private InventoryStockService inventoryStockService;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private OrderPaymentSettlementService settlementService;

    @Test
    void succeededAppliesOnceAndPublishesPaidEvent() {
        Order order = pendingOrder();
        when(orderRepository.findByIdForUpdate(BigInteger.TEN)).thenReturn(Optional.of(order));

        OrderPaymentSettlementService.Outcome first = settlementService.settle(succeeded());
        OrderPaymentSettlementService.Outcome second = settlementService.settle(succeeded());

        assertThat(first).isEqualTo(OrderPaymentSettlementService.Outcome.APPLIED_PAID);
        assertThat(second).isEqualTo(OrderPaymentSettlementService.Outcome.ALREADY_TERMINAL);
        assertThat(order.getStatus()).isEqualTo(CheckoutOrderFactory.ORDER_PAID);
        verify(eventPublisher).publishEvent(any(OrderPlacedEvent.class));
        verify(inventoryStockService, never()).restoreForOrderItems(any());
    }

    @Test
    void failedRestoresStockOnce() {
        Order order = pendingOrder();
        when(orderRepository.findByIdForUpdate(BigInteger.TEN)).thenReturn(Optional.of(order));

        OrderPaymentSettlementService.Outcome first = settlementService.settle(failed());
        OrderPaymentSettlementService.Outcome second = settlementService.settle(failed());

        assertThat(first).isEqualTo(OrderPaymentSettlementService.Outcome.APPLIED_FAILED);
        assertThat(second).isEqualTo(OrderPaymentSettlementService.Outcome.ALREADY_TERMINAL);
        assertThat(order.getStatus()).isEqualTo(CheckoutOrderFactory.ORDER_CANCELLED);
        assertThat(order.getPayment().getStatus()).isEqualTo(CheckoutOrderFactory.PAYMENT_FAILED);
        verify(inventoryStockService).restoreForOrderItems(order.getOrderItems());
        ArgumentCaptor<OrderPaymentFailedEvent> eventCaptor = ArgumentCaptor.forClass(OrderPaymentFailedEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().status()).isEqualTo(CheckoutOrderFactory.ORDER_CANCELLED);
    }

    private static PaymentStatusMessage succeeded() {
        return new PaymentStatusMessage("evt_1", BigInteger.TEN, "pi_1", PaymentStatusMessage.SUCCEEDED, null);
    }

    private static PaymentStatusMessage failed() {
        return new PaymentStatusMessage(
                "evt_2", BigInteger.TEN, "pi_1", PaymentStatusMessage.FAILED, PaymentDeclineMapper.INSUFFICIENT_FUNDS);
    }

    private static Order pendingOrder() {
        Order order = new Order();
        order.setId(BigInteger.TEN);
        order.setStatus(CheckoutOrderFactory.ORDER_PENDING);
        Payment payment = new Payment();
        payment.setStatus(CheckoutOrderFactory.PAYMENT_PENDING);
        payment.setProviderReference("pi_1");
        payment.setOrder(order);
        order.setPayment(payment);
        Product product = new Product();
        product.setId(BigInteger.ONE);
        OrderItem item = new OrderItem();
        item.setProduct(product);
        item.setQuantity(1);
        item.setOrder(order);
        order.setOrderItems(new ArrayList<>());
        order.getOrderItems().add(item);
        return order;
    }
}
