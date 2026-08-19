package backend.service.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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
import backend.repository.OrderRepository;
import backend.service.cart.CartService;
import backend.service.checkout.CheckoutOrderFactory;
import backend.service.inventory.InventoryStockService;
import backend.service.payment.OrderPaymentSettlementService;
import backend.service.payment.StripePaymentClient;
import backend.service.payment.StripePaymentIntent;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrderCancellationServiceTest {

    private static final UUID OWNER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final BigInteger ORDER_ID = BigInteger.TEN;

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private StripePaymentClient stripePaymentClient;
    @Mock
    private OrderPaymentSettlementService orderPaymentSettlementService;
    @Mock
    private CartService cartService;
    @Mock
    private InventoryStockService inventoryStockService;

    private OrderCancellationService orderCancellationService;

    @BeforeEach
    void setUp() {
        orderCancellationService = new OrderCancellationService(
                orderRepository,
                stripePaymentClient,
                orderPaymentSettlementService,
                cartService);
    }

    @Test
    void cancelPendingCancelsStripeSettlesAndRestoresCart() {
        Order pending = ownedPending("pi_open");
        Order cancelled = ownedCancelled();
        when(orderRepository.findByIdForUpdate(ORDER_ID)).thenReturn(Optional.of(pending));
        when(stripePaymentClient.retrievePaymentIntent("pi_open"))
                .thenReturn(new StripePaymentIntent("pi_open", null, "requires_payment_method"));
        when(orderPaymentSettlementService.settle(any(PaymentStatusMessage.class)))
                .thenReturn(OrderPaymentSettlementService.Outcome.APPLIED_FAILED);
        when(orderRepository.findWithDetailGraphById(ORDER_ID)).thenReturn(Optional.of(cancelled));

        OrderResponse response = orderCancellationService.cancel(OWNER_ID, ORDER_ID);

        verify(stripePaymentClient).cancelPaymentIntent("pi_open");
        ArgumentCaptor<PaymentStatusMessage> captor = ArgumentCaptor.forClass(PaymentStatusMessage.class);
        verify(orderPaymentSettlementService).settle(captor.capture());
        assertThat(captor.getValue().status()).isEqualTo(PaymentStatusMessage.CANCELED);
        verify(cartService).restoreOrderItems(cancelled, null, null);
        verifyNoInteractions(inventoryStockService);
        assertThat(response.status()).isEqualTo("cancelled");
        assertThat(response.cancellable()).isFalse();
    }

    @Test
    void succeededPaymentIntentSettlesPaidAndRejectsCancel() {
        Order pending = ownedPending("pi_paid");
        when(orderRepository.findByIdForUpdate(ORDER_ID)).thenReturn(Optional.of(pending));
        when(stripePaymentClient.retrievePaymentIntent("pi_paid"))
                .thenReturn(new StripePaymentIntent("pi_paid", null, "succeeded"));
        when(orderPaymentSettlementService.settle(any(PaymentStatusMessage.class)))
                .thenReturn(OrderPaymentSettlementService.Outcome.APPLIED_PAID);

        assertThatThrownBy(() -> orderCancellationService.cancel(OWNER_ID, ORDER_ID))
                .isInstanceOf(OrderNotCancellableException.class);

        ArgumentCaptor<PaymentStatusMessage> captor = ArgumentCaptor.forClass(PaymentStatusMessage.class);
        verify(orderPaymentSettlementService).settle(captor.capture());
        assertThat(captor.getValue().status()).isEqualTo(PaymentStatusMessage.SUCCEEDED);
        verify(stripePaymentClient, never()).cancelPaymentIntent(any());
        verify(cartService, never()).restoreOrderItems(any(), any(), any());
        verifyNoInteractions(inventoryStockService);
    }

    @Test
    void nonPendingOrderIsNotCancellable() {
        Order paid = ownedPending("pi_done");
        paid.setStatus(CheckoutOrderFactory.ORDER_PAID);
        when(orderRepository.findByIdForUpdate(ORDER_ID)).thenReturn(Optional.of(paid));

        assertThatThrownBy(() -> orderCancellationService.cancel(OWNER_ID, ORDER_ID))
                .isInstanceOf(OrderNotCancellableException.class);

        verifyNoInteractions(stripePaymentClient);
        verify(orderPaymentSettlementService, never()).settle(any());
        verify(cartService, never()).restoreOrderItems(any(), any(), any());
    }

    @Test
    void foreignOrderIsNotFound() {
        Order pending = ownedPending("pi_open");
        User other = new User();
        other.setId(UUID.fromString("22222222-2222-2222-2222-222222222222"));
        pending.setUser(other);
        when(orderRepository.findByIdForUpdate(ORDER_ID)).thenReturn(Optional.of(pending));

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
