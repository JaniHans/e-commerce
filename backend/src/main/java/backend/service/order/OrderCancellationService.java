package backend.service.order;

import backend.dto.checkout.OrderResponse;
import backend.entity.Order;
import backend.entity.Payment;
import backend.exception.OrderNotCancellableException;
import backend.exception.ResourceNotFoundException;
import backend.messaging.PaymentStatusMessage;
import backend.repository.OrderRepository;
import backend.service.cart.CartService;
import backend.service.checkout.CheckoutOrderFactory;
import backend.service.checkout.CheckoutOrderMapper;
import backend.service.payment.OrderPaymentSettlementService;
import backend.service.payment.StripePaymentClient;
import backend.service.payment.StripePaymentIntent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.util.UUID;

/**
 * Shopper-initiated cancel for pending orders. Stock restore runs only inside
 * {@link OrderPaymentSettlementService#settle}; this type restores the cart
 * afterwards, matching {@code PendingOrderExpiryTask}.
 */
@Slf4j
@Service
public class OrderCancellationService {

    private static final String STRIPE_SUCCEEDED = "succeeded";
    private static final String STRIPE_CANCELED = "canceled";

    private final OrderRepository orderRepository;
    private final StripePaymentClient stripePaymentClient;
    private final OrderPaymentSettlementService orderPaymentSettlementService;
    private final CartService cartService;

    public OrderCancellationService(
            OrderRepository orderRepository,
            StripePaymentClient stripePaymentClient,
            OrderPaymentSettlementService orderPaymentSettlementService,
            CartService cartService) {
        this.orderRepository = orderRepository;
        this.stripePaymentClient = stripePaymentClient;
        this.orderPaymentSettlementService = orderPaymentSettlementService;
        this.cartService = cartService;
    }

    /**
     * Cancels a pending order owned by {@code userId}.
     *
     * @param userId  JWT subject
     * @param orderId path id
     * @return cancelled order payload
     * @throws ResourceNotFoundException     if the order is missing or not owned
     * @throws OrderNotCancellableException if status is not pending or Stripe already succeeded
     */
    @Transactional
    public OrderResponse cancel(UUID userId, BigInteger orderId) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        OrderQueryService.requireOwner(order, userId);
        if (!CheckoutOrderFactory.ORDER_PENDING.equals(order.getStatus())) {
            log.info("Cancel rejected; not pending [orderId={}, status={}]", orderId, order.getStatus());
            throw new OrderNotCancellableException();
        }
        applyStripeThenSettle(order);
        Order cancelled = orderRepository.findWithDetailGraphById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        log.info("Order cancelled by user [orderId={}, status={}]", cancelled.getId(), cancelled.getStatus());
        return CheckoutOrderMapper.toResponse(cancelled);
    }

    private void applyStripeThenSettle(Order order) {
        BigInteger orderId = order.getId();
        Payment payment = order.getPayment();
        String paymentIntentId = payment == null ? null : payment.getProviderReference();
        if (paymentIntentId != null && !paymentIntentId.isBlank()) {
            StripePaymentIntent intent = stripePaymentClient.retrievePaymentIntent(paymentIntentId);
            if (STRIPE_SUCCEEDED.equals(intent.status())) {
                settle(orderId, paymentIntentId, PaymentStatusMessage.SUCCEEDED);
                log.info("Cancel rejected; payment already succeeded [orderId={}]", orderId);
                throw new OrderNotCancellableException();
            }
            if (!STRIPE_CANCELED.equals(intent.status())) {
                stripePaymentClient.cancelPaymentIntent(paymentIntentId);
            }
        }
        OrderPaymentSettlementService.Outcome outcome =
                settle(orderId, paymentIntentId, PaymentStatusMessage.CANCELED);
        if (outcome == OrderPaymentSettlementService.Outcome.APPLIED_FAILED) {
            restoreCart(orderId);
            return;
        }
        log.info("Cancel rejected; settlement did not cancel [orderId={}, outcome={}]", orderId, outcome);
        throw new OrderNotCancellableException();
    }

    private void restoreCart(BigInteger orderId) {
        Order graph = orderRepository.findWithDetailGraphById(orderId).orElse(null);
        if (graph != null) {
            cartService.restoreOrderItems(graph, null, null);
        }
    }

    private OrderPaymentSettlementService.Outcome settle(
            BigInteger orderId,
            String paymentIntentId,
            String status) {
        PaymentStatusMessage message = new PaymentStatusMessage(
                "cancel:" + orderId,
                orderId,
                paymentIntentId,
                status,
                null);
        return orderPaymentSettlementService.settle(message);
    }
}
