package backend.service.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import backend.dto.checkout.OrderResponse;
import backend.entity.Order;
import backend.entity.Payment;
import backend.entity.User;
import backend.exception.OrderNotCancellableException;
import backend.exception.ResourceNotFoundException;
import backend.messaging.PaymentStatusMessage;
import backend.messaging.PaymentStatusPublisher;
import backend.repository.OrderRepository;
import backend.repository.OrderStatusEventRepository;
import backend.service.checkout.CheckoutOrderFactory;
import backend.service.delivery.DeliveryOptionService;
import backend.service.inventory.InventoryStockService;
import backend.service.payment.OrderPaymentSettlementService;
import backend.service.payment.StripePaymentClient;
import backend.service.payment.StripePaymentIntent;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrderCancellationServiceTest {

    private static final UUID OWNER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final BigInteger ORDER_ID = BigInteger.TEN;

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private OrderStatusEventRepository orderStatusEventRepository;
    @Mock
    private StripePaymentClient stripePaymentClient;
    @Mock
    private OrderPaymentSettlementService orderPaymentSettlementService;
    @Mock
    private PaymentStatusPublisher paymentStatusPublisher;
    @Mock
    private InventoryStockService inventoryStockService;
    @Mock
    private jakarta.persistence.EntityManager entityManager;
    @Mock
    private DeliveryOptionService deliveryOptionService;

    private OrderCancellationService orderCancellationService;

    @BeforeEach
    void setUp() {
        orderCancellationService = new OrderCancellationService(
                orderRepository,
                orderStatusEventRepository,
                stripePaymentClient,
                orderPaymentSettlementService,
                paymentStatusPublisher,
                entityManager,
                deliveryOptionService);
    }

    @Test
    void cancelPendingCancelsStripeSettlesAndRestoresCart() {
        Order pending = ownedPending("pi_open");
        Order cancelled = ownedCancelled();
        when(orderRepository.findWithSettlementGraphById(ORDER_ID)).thenReturn(Optional.of(pending));
        when(stripePaymentClient.retrievePaymentIntent("pi_open"))
                .thenReturn(new StripePaymentIntent("pi_open", null, "requires_payment_method"));
        when(orderPaymentSettlementService.settle(any(PaymentStatusMessage.class)))
                .thenReturn(OrderPaymentSettlementService.Outcome.APPLIED_FAILED);
        when(orderRepository.findWithDetailGraphById(ORDER_ID)).thenReturn(Optional.of(cancelled));
        when(orderStatusEventRepository.findByOrder_IdOrderByOccurredAtAscIdAsc(ORDER_ID)).thenReturn(List.of());

        OrderResponse response = orderCancellationService.cancel(OWNER_ID, ORDER_ID);

        verify(stripePaymentClient).cancelPaymentIntent("pi_open");
        ArgumentCaptor<PaymentStatusMessage> captor = ArgumentCaptor.forClass(PaymentStatusMessage.class);
        verify(orderPaymentSettlementService).settle(captor.capture());
        assertThat(captor.getValue().status()).isEqualTo(PaymentStatusMessage.CANCELED);
        verify(paymentStatusPublisher).publish(any(PaymentStatusMessage.class));
        verifyNoInteractions(inventoryStockService);
        assertThat(response.status()).isEqualTo("cancelled");
        assertThat(response.cancellable()).isFalse();
    }

    @Test
    void succeededPaymentIntentRefundsInsteadOfRejecting() {
        Order pending = ownedPending("pi_paid");
        Order cancelled = ownedCancelled();
        cancelled.getPayment().setStatus(CheckoutOrderFactory.PAYMENT_REFUNDED);
        when(orderRepository.findWithSettlementGraphById(ORDER_ID)).thenReturn(Optional.of(pending));
        when(stripePaymentClient.retrievePaymentIntent("pi_paid"))
                .thenReturn(new StripePaymentIntent("pi_paid", null, "succeeded"));
        when(orderPaymentSettlementService.settle(any(PaymentStatusMessage.class)))
                .thenReturn(OrderPaymentSettlementService.Outcome.APPLIED_REFUNDED);
        when(orderRepository.findWithDetailGraphById(ORDER_ID)).thenReturn(Optional.of(cancelled));
        when(orderStatusEventRepository.findByOrder_IdOrderByOccurredAtAscIdAsc(ORDER_ID)).thenReturn(List.of());

        OrderResponse response = orderCancellationService.cancel(OWNER_ID, ORDER_ID);

        InOrder inOrder = inOrder(orderPaymentSettlementService, stripePaymentClient);
        inOrder.verify(orderPaymentSettlementService).settle(any(PaymentStatusMessage.class));
        inOrder.verify(stripePaymentClient).createRefund(eq("pi_paid"), eq(ORDER_ID), eq("refund-" + ORDER_ID));
        verify(stripePaymentClient, never()).cancelPaymentIntent(any());
        ArgumentCaptor<PaymentStatusMessage> captor = ArgumentCaptor.forClass(PaymentStatusMessage.class);
        verify(orderPaymentSettlementService).settle(captor.capture());
        assertThat(captor.getValue().status()).isEqualTo(PaymentStatusMessage.REFUNDED);
        assertThat(response.status()).isEqualTo("cancelled");
    }

    @Test
    void paidOrderIsRefunded() {
        Order paid = ownedPending("pi_done");
        paid.setStatus(CheckoutOrderFactory.ORDER_PAID);
        paid.getPayment().setStatus(CheckoutOrderFactory.PAYMENT_SUCCEEDED);
        Order cancelled = ownedCancelled();
        cancelled.getPayment().setStatus(CheckoutOrderFactory.PAYMENT_REFUNDED);
        when(orderRepository.findWithSettlementGraphById(ORDER_ID)).thenReturn(Optional.of(paid));
        when(orderPaymentSettlementService.settle(any(PaymentStatusMessage.class)))
                .thenReturn(OrderPaymentSettlementService.Outcome.APPLIED_REFUNDED);
        when(orderRepository.findWithDetailGraphById(ORDER_ID)).thenReturn(Optional.of(cancelled));
        when(orderStatusEventRepository.findByOrder_IdOrderByOccurredAtAscIdAsc(ORDER_ID)).thenReturn(List.of());

        OrderResponse response = orderCancellationService.cancel(OWNER_ID, ORDER_ID);

        InOrder inOrder = inOrder(orderPaymentSettlementService, stripePaymentClient);
        inOrder.verify(orderPaymentSettlementService).settle(any(PaymentStatusMessage.class));
        inOrder.verify(stripePaymentClient).createRefund(eq("pi_done"), eq(ORDER_ID), eq("refund-" + ORDER_ID));
        assertThat(response.status()).isEqualTo("cancelled");
    }

    @Test
    void settlementThrowPreventsStripeRefund() {
        Order paid = ownedPaid("pi_done");
        when(orderRepository.findWithSettlementGraphById(ORDER_ID)).thenReturn(Optional.of(paid));
        when(orderPaymentSettlementService.settle(any(PaymentStatusMessage.class)))
                .thenThrow(new IllegalStateException("settlement failed"));

        assertThatThrownBy(() -> orderCancellationService.cancel(OWNER_ID, ORDER_ID))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("settlement failed");

        verify(stripePaymentClient, never()).createRefund(any(), any(), any());
    }

    @Test
    void stripeRefundFailureAfterSettlementPropagates() {
        Order paid = ownedPaid("pi_done");
        when(orderRepository.findWithSettlementGraphById(ORDER_ID)).thenReturn(Optional.of(paid));
        when(orderPaymentSettlementService.settle(any(PaymentStatusMessage.class)))
                .thenReturn(OrderPaymentSettlementService.Outcome.APPLIED_REFUNDED);
        doThrow(new IllegalStateException("stripe refund failed"))
                .when(stripePaymentClient)
                .createRefund(eq("pi_done"), eq(ORDER_ID), eq("refund-" + ORDER_ID));

        assertThatThrownBy(() -> orderCancellationService.cancel(OWNER_ID, ORDER_ID))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("stripe refund failed");

        InOrder inOrder = inOrder(orderPaymentSettlementService, stripePaymentClient);
        inOrder.verify(orderPaymentSettlementService).settle(any(PaymentStatusMessage.class));
        inOrder.verify(stripePaymentClient).createRefund(eq("pi_done"), eq(ORDER_ID), eq("refund-" + ORDER_ID));
    }

    @Test
    void alreadyRefundedCancelRetriesStripeOnly() {
        Order refunded = ownedRefunded("pi_done");
        when(orderRepository.findWithSettlementGraphById(ORDER_ID)).thenReturn(Optional.of(refunded));
        when(orderRepository.findWithDetailGraphById(ORDER_ID)).thenReturn(Optional.of(refunded));
        when(orderStatusEventRepository.findByOrder_IdOrderByOccurredAtAscIdAsc(ORDER_ID)).thenReturn(List.of());

        OrderResponse response = orderCancellationService.cancel(OWNER_ID, ORDER_ID);

        verify(stripePaymentClient).createRefund(eq("pi_done"), eq(ORDER_ID), eq("refund-" + ORDER_ID));
        verify(orderPaymentSettlementService, never()).settle(any());
        assertThat(response.status()).isEqualTo("cancelled");
    }

    @Test
    void shippedOrderIsNotCancellable() {
        Order shipped = ownedPending("pi_done");
        shipped.setStatus(CheckoutOrderFactory.ORDER_SHIPPED);
        when(orderRepository.findWithSettlementGraphById(ORDER_ID)).thenReturn(Optional.of(shipped));

        assertThatThrownBy(() -> orderCancellationService.cancel(OWNER_ID, ORDER_ID))
                .isInstanceOf(OrderNotCancellableException.class);

        verifyNoInteractions(stripePaymentClient);
        verify(orderPaymentSettlementService, never()).settle(any());
    }

    @Test
    void foreignOrderIsNotFound() {
        Order pending = ownedPending("pi_open");
        User other = new User();
        other.setId(UUID.fromString("22222222-2222-2222-2222-222222222222"));
        pending.setUser(other);
        when(orderRepository.findWithSettlementGraphById(ORDER_ID)).thenReturn(Optional.of(pending));

        assertThatThrownBy(() -> orderCancellationService.cancel(OWNER_ID, ORDER_ID))
                .isInstanceOf(ResourceNotFoundException.class);

        verifyNoInteractions(stripePaymentClient);
        verify(orderPaymentSettlementService, never()).settle(any());
    }

    private static Order ownedPending(String paymentIntentId) {
        Order order = baseOrder(CheckoutOrderFactory.ORDER_PENDING);
        Payment payment = new Payment();
        payment.setProviderReference(paymentIntentId);
        payment.setStatus(CheckoutOrderFactory.PAYMENT_PENDING);
        payment.setOrder(order);
        order.setPayment(payment);
        return order;
    }

    private static Order ownedPaid(String paymentIntentId) {
        Order order = ownedPending(paymentIntentId);
        order.setStatus(CheckoutOrderFactory.ORDER_PAID);
        order.getPayment().setStatus(CheckoutOrderFactory.PAYMENT_SUCCEEDED);
        return order;
    }

    private static Order ownedRefunded(String paymentIntentId) {
        Order order = ownedCancelled();
        order.getPayment().setProviderReference(paymentIntentId);
        order.getPayment().setStatus(CheckoutOrderFactory.PAYMENT_REFUNDED);
        return order;
    }

    private static Order ownedCancelled() {
        Order order = baseOrder(CheckoutOrderFactory.ORDER_CANCELLED);
        Payment payment = new Payment();
        payment.setStatus(CheckoutOrderFactory.PAYMENT_FAILED);
        payment.setOrder(order);
        order.setPayment(payment);
        return order;
    }

    private static Order baseOrder(String status) {
        Order order = new Order();
        order.setId(ORDER_ID);
        order.setStatus(status);
        order.setCreatedAt(Instant.parse("2026-08-16T12:00:00Z"));
        order.setUpdatedAt(Instant.parse("2026-08-16T12:10:00Z"));
        order.setShippingAmount(new BigDecimal("4.90"));
        User user = new User();
        user.setId(OWNER_ID);
        order.setUser(user);
        return order;
    }
}
