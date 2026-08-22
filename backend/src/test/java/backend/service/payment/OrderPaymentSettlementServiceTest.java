package backend.service.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.entity.Order;
import backend.entity.OrderItem;
import backend.entity.Payment;
import backend.entity.Product;
import backend.event.OrderPaymentFailedEvent;
import backend.event.OrderPlacedEvent;
import backend.exception.InsufficientStockException;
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
    @Mock
    private backend.service.cart.CartService cartService;
    @Mock
    private StripePaymentClient stripePaymentClient;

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
        verify(eventPublisher, org.mockito.Mockito.times(1)).publishEvent(any(OrderPlacedEvent.class));
        verify(inventoryStockService, never()).restoreForOrderItems(any());
    }

    @Test
    void retryableFailedDoesNotCancelOrRestoreStock() {
        Order order = pendingOrder();
        when(orderRepository.findByIdForUpdate(BigInteger.TEN)).thenReturn(Optional.of(order));

        OrderPaymentSettlementService.Outcome outcome = settlementService.settle(failed());

        assertThat(outcome).isEqualTo(OrderPaymentSettlementService.Outcome.IGNORED_RETRYABLE);
        assertThat(order.getStatus()).isEqualTo(CheckoutOrderFactory.ORDER_PENDING);
        verify(inventoryStockService, never()).restoreForOrderItems(any());
        verify(cartService, never()).restoreOrderItems(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void canceledRestoresStockOnce() {
        Order order = pendingOrder();
        when(orderRepository.findByIdForUpdate(BigInteger.TEN)).thenReturn(Optional.of(order));

        OrderPaymentSettlementService.Outcome first = settlementService.settle(canceled());
        OrderPaymentSettlementService.Outcome second = settlementService.settle(canceled());

        assertThat(first).isEqualTo(OrderPaymentSettlementService.Outcome.APPLIED_FAILED);
        assertThat(second).isEqualTo(OrderPaymentSettlementService.Outcome.ALREADY_TERMINAL);
        assertThat(order.getStatus()).isEqualTo(CheckoutOrderFactory.ORDER_CANCELLED);
        assertThat(order.getPayment().getStatus()).isEqualTo(CheckoutOrderFactory.PAYMENT_FAILED);
        verify(inventoryStockService).restoreForOrderItems(order.getOrderItems());
        verify(cartService).restoreOrderItems(order);
        ArgumentCaptor<OrderPaymentFailedEvent> eventCaptor = ArgumentCaptor.forClass(OrderPaymentFailedEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().status()).isEqualTo(CheckoutOrderFactory.ORDER_CANCELLED);
    }

    @Test
    void succeededAfterCanceledReholdsStockAndMarksPaid() {
        Order order = pendingOrder();
        when(orderRepository.findByIdForUpdate(BigInteger.TEN)).thenReturn(Optional.of(order));

        settlementService.settle(canceled());
        OrderPaymentSettlementService.Outcome paid = settlementService.settle(succeeded());

        assertThat(paid).isEqualTo(OrderPaymentSettlementService.Outcome.APPLIED_PAID);
        assertThat(order.getStatus()).isEqualTo(CheckoutOrderFactory.ORDER_PAID);
        verify(inventoryStockService).decrementForOrderItems(order.getOrderItems());
        verify(eventPublisher).publishEvent(any(OrderPlacedEvent.class));
    }

    @Test
    void succeededAfterCanceledDoesNotMarkPaidWhenReholdFails() {
        Order order = pendingOrder();
        when(orderRepository.findByIdForUpdate(BigInteger.TEN)).thenReturn(Optional.of(order));
        org.mockito.Mockito.doThrow(new InsufficientStockException("Requested quantity exceeds available stock"))
                .when(inventoryStockService)
                .decrementForOrderItems(any());

        settlementService.settle(canceled());
        OrderPaymentSettlementService.Outcome outcome = settlementService.settle(succeeded());

        assertThat(outcome).isEqualTo(OrderPaymentSettlementService.Outcome.APPLIED_REFUNDED);
        assertThat(order.getStatus()).isEqualTo(CheckoutOrderFactory.ORDER_CANCELLED);
        assertThat(order.getPayment().getStatus()).isEqualTo(CheckoutOrderFactory.PAYMENT_REFUNDED);
        verify(stripePaymentClient).createRefund(
                eq("pi_1"), eq(BigInteger.TEN), eq("late-success-refund-" + BigInteger.TEN));
        verify(eventPublisher, never()).publishEvent(any(OrderPlacedEvent.class));
        verify(eventPublisher).publishEvent(any(backend.event.OrderRefundedEvent.class));
    }

    @Test
    void refundedAppliesOnceAndRestoresStockWithoutCart() {
        Order order = pendingOrder();
        order.setStatus(CheckoutOrderFactory.ORDER_PAID);
        order.getPayment().setStatus(CheckoutOrderFactory.PAYMENT_SUCCEEDED);
        when(orderRepository.findByIdForUpdate(BigInteger.TEN)).thenReturn(Optional.of(order));

        PaymentStatusMessage refunded = new PaymentStatusMessage(
                "evt_r", BigInteger.TEN, "pi_1", PaymentStatusMessage.REFUNDED, null);
        OrderPaymentSettlementService.Outcome first = settlementService.settle(refunded);
        OrderPaymentSettlementService.Outcome second = settlementService.settle(refunded);

        assertThat(first).isEqualTo(OrderPaymentSettlementService.Outcome.APPLIED_REFUNDED);
        assertThat(second).isEqualTo(OrderPaymentSettlementService.Outcome.ALREADY_TERMINAL);
        assertThat(order.getStatus()).isEqualTo(CheckoutOrderFactory.ORDER_CANCELLED);
        assertThat(order.getPayment().getStatus()).isEqualTo(CheckoutOrderFactory.PAYMENT_REFUNDED);
        verify(inventoryStockService).restoreForOrderItems(order.getOrderItems());
        verify(cartService, never()).restoreOrderItems(any());
        verify(eventPublisher).publishEvent(any(backend.event.OrderRefundedEvent.class));
        verify(eventPublisher, never()).publishEvent(any(OrderPaymentFailedEvent.class));
        verify(eventPublisher, never()).publishEvent(any(OrderPlacedEvent.class));
    }

    private static PaymentStatusMessage succeeded() {
        return new PaymentStatusMessage("evt_1", BigInteger.TEN, "pi_1", PaymentStatusMessage.SUCCEEDED, null);
    }

    private static PaymentStatusMessage failed() {
        return new PaymentStatusMessage(
                "evt_2", BigInteger.TEN, "pi_1", PaymentStatusMessage.FAILED, PaymentDeclineMapper.INSUFFICIENT_FUNDS);
    }

    private static PaymentStatusMessage canceled() {
        return new PaymentStatusMessage("evt_3", BigInteger.TEN, "pi_1", PaymentStatusMessage.CANCELED, null);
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
