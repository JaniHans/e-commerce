package backend.service.checkout;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.config.CheckoutProperties;
import backend.entity.Order;
import backend.entity.Payment;
import backend.messaging.PaymentStatusMessage;
import backend.repository.OrderRepository;
import backend.service.cart.CartService;
import backend.service.payment.OrderPaymentSettlementService;
import backend.service.payment.StripePaymentClient;
import backend.service.payment.StripePaymentIntent;
import java.math.BigInteger;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;

@ExtendWith(MockitoExtension.class)
class PendingOrderExpiryTaskTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private StripePaymentClient stripePaymentClient;
    @Mock
    private OrderPaymentSettlementService orderPaymentSettlementService;
    @Mock
    private CartService cartService;
    @Mock
    private PlatformTransactionManager transactionManager;

    private PendingOrderExpiryTask expiryTask;

    @BeforeEach
    void setUp() {
        CheckoutProperties properties = new CheckoutProperties();
        properties.setPendingTtl(Duration.ofMinutes(30));
        properties.setExpiryInterval(Duration.ofMinutes(5));
        expiryTask = new PendingOrderExpiryTask(
                orderRepository,
                properties,
                stripePaymentClient,
                orderPaymentSettlementService,
                cartService,
                transactionManager);
    }

    @Test
    void expireOneCancelsOpenIntentAndSettlesCanceled() {
        Order order = pendingOrder("pi_stale");
        when(orderRepository.findByIdForUpdate(BigInteger.TEN)).thenReturn(Optional.of(order));
        when(stripePaymentClient.retrievePaymentIntent("pi_stale"))
                .thenReturn(new StripePaymentIntent("pi_stale", null, "requires_payment_method"));
        when(orderPaymentSettlementService.settle(any(PaymentStatusMessage.class)))
                .thenReturn(OrderPaymentSettlementService.Outcome.APPLIED_FAILED);
        when(orderRepository.findWithSettlementGraphById(BigInteger.TEN)).thenReturn(Optional.of(order));

        expiryTask.expireOne(BigInteger.TEN);

        verify(stripePaymentClient).cancelPaymentIntent("pi_stale");
        ArgumentCaptor<PaymentStatusMessage> captor = ArgumentCaptor.forClass(PaymentStatusMessage.class);
        verify(orderPaymentSettlementService).settle(captor.capture());
        org.assertj.core.api.Assertions.assertThat(captor.getValue().status())
                .isEqualTo(PaymentStatusMessage.CANCELED);
        verify(cartService).restoreOrderItems(order, null, null);
    }

    @Test
    void expireOneSettlesPaidWhenStripeAlreadySucceeded() {
        Order order = pendingOrder("pi_paid");
        when(orderRepository.findByIdForUpdate(BigInteger.TEN)).thenReturn(Optional.of(order));
        when(stripePaymentClient.retrievePaymentIntent("pi_paid"))
                .thenReturn(new StripePaymentIntent("pi_paid", null, "succeeded"));
        when(orderPaymentSettlementService.settle(any(PaymentStatusMessage.class)))
                .thenReturn(OrderPaymentSettlementService.Outcome.APPLIED_PAID);

        expiryTask.expireOne(BigInteger.TEN);

        verify(stripePaymentClient, never()).cancelPaymentIntent(any());
        ArgumentCaptor<PaymentStatusMessage> captor = ArgumentCaptor.forClass(PaymentStatusMessage.class);
        verify(orderPaymentSettlementService).settle(captor.capture());
        org.assertj.core.api.Assertions.assertThat(captor.getValue().status())
                .isEqualTo(PaymentStatusMessage.SUCCEEDED);
        verify(cartService, never()).restoreOrderItems(any(), any(), any());
    }

    @Test
    void expireOneSkipsOrdersThatAreNoLongerPending() {
        Order order = pendingOrder("pi_done");
        order.setStatus(CheckoutOrderFactory.ORDER_PAID);
        when(orderRepository.findByIdForUpdate(BigInteger.TEN)).thenReturn(Optional.of(order));

        expiryTask.expireOne(BigInteger.TEN);

        verify(stripePaymentClient, never()).retrievePaymentIntent(any());
        verify(orderPaymentSettlementService, never()).settle(any());
    }

    private static Order pendingOrder(String paymentIntentId) {
        Order order = new Order();
        order.setId(BigInteger.TEN);
        order.setStatus(CheckoutOrderFactory.ORDER_PENDING);
        Payment payment = new Payment();
        payment.setProviderReference(paymentIntentId);
        payment.setStatus(CheckoutOrderFactory.PAYMENT_PENDING);
        payment.setOrder(order);
        order.setPayment(payment);
        return order;
    }
}
