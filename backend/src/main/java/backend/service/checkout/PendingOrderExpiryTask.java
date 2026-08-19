package backend.service.checkout;

import backend.config.CheckoutProperties;
import backend.entity.Order;
import backend.entity.Payment;
import backend.messaging.PaymentStatusMessage;
import backend.repository.OrderRepository;
import backend.service.cart.CartService;
import backend.service.payment.OrderPaymentSettlementService;
import backend.service.payment.StripePaymentClient;
import backend.service.payment.StripePaymentIntent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigInteger;
import java.time.Instant;
import java.util.List;

/**
 * Worker that releases abandoned pending holds: cancel Stripe PI when needed,
 * settle cancelled, restore stock (and user carts).
 * <p>
 * Same in-process {@code @Scheduled} style as {@code TwoFactorChallengeCleanupTask}.
 * </p>
 */
@Slf4j
@Component
public class PendingOrderExpiryTask {

    static final int BATCH_SIZE = 50;

    private final OrderRepository orderRepository;
    private final CheckoutProperties checkoutProperties;
    private final StripePaymentClient stripePaymentClient;
    private final OrderPaymentSettlementService orderPaymentSettlementService;
    private final CartService cartService;
    private final TransactionTemplate transactionTemplate;

    public PendingOrderExpiryTask(
            OrderRepository orderRepository,
            CheckoutProperties checkoutProperties,
            StripePaymentClient stripePaymentClient,
            OrderPaymentSettlementService orderPaymentSettlementService,
            CartService cartService,
            PlatformTransactionManager transactionManager) {
        this.orderRepository = orderRepository;
        this.checkoutProperties = checkoutProperties;
        this.stripePaymentClient = stripePaymentClient;
        this.orderPaymentSettlementService = orderPaymentSettlementService;
        this.cartService = cartService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    /**
     * Cancels pending orders older than {@code app.checkout.pending-ttl}.
     */
    @Scheduled(
            fixedDelayString = "${app.checkout.expiry-interval}",
            initialDelayString = "${app.checkout.expiry-interval}")
    public void expireDueHolds() {
        Instant cutoff = Instant.now().minus(checkoutProperties.getPendingTtl());
        List<BigInteger> ids = orderRepository.findIdsByStatusAndCreatedAtBefore(
                CheckoutOrderFactory.ORDER_PENDING,
                cutoff,
                PageRequest.of(0, BATCH_SIZE));
        if (ids.isEmpty()) {
            return;
        }
        log.info("Pending order expiry worker found {} hold(s) older than {}", ids.size(), cutoff);
        for (BigInteger orderId : ids) {
            try {
                transactionTemplate.executeWithoutResult(status -> expireOne(orderId));
            } catch (RuntimeException exception) {
                log.error("Pending order expiry failed [orderId={}]", orderId, exception);
            }
        }
    }

    void expireOne(BigInteger orderId) {
        Order order = orderRepository.findByIdForUpdate(orderId).orElse(null);
        if (order == null || !CheckoutOrderFactory.ORDER_PENDING.equals(order.getStatus())) {
            return;
        }
        Payment payment = order.getPayment();
        String paymentIntentId = payment == null ? null : payment.getProviderReference();
        if (paymentIntentId != null && !paymentIntentId.isBlank()) {
            StripePaymentIntent intent = stripePaymentClient.retrievePaymentIntent(paymentIntentId);
            if (CheckoutService.STRIPE_SUCCEEDED.equals(intent.status())) {
                settle(orderId, paymentIntentId, PaymentStatusMessage.SUCCEEDED);
                return;
            }
            if (!CheckoutService.STRIPE_CANCELED.equals(intent.status())) {
                stripePaymentClient.cancelPaymentIntent(paymentIntentId);
            }
        }
        OrderPaymentSettlementService.Outcome outcome =
                settle(orderId, paymentIntentId, PaymentStatusMessage.CANCELED);
        if (outcome == OrderPaymentSettlementService.Outcome.APPLIED_FAILED) {
            Order graph = orderRepository.findWithSettlementGraphById(orderId).orElse(null);
            if (graph != null) {
                cartService.restoreOrderItems(graph, null, null);
            }
        }
    }

    private OrderPaymentSettlementService.Outcome settle(
            BigInteger orderId,
            String paymentIntentId,
            String status) {
        PaymentStatusMessage message = new PaymentStatusMessage(
                "expiry:" + orderId,
                orderId,
                paymentIntentId,
                status,
                null);
        return orderPaymentSettlementService.settle(message);
    }
}
