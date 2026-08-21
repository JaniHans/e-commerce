package backend.service.payment;

import backend.config.StripeProperties;
import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.model.StripeError;
import com.stripe.net.RequestOptions;
import com.stripe.param.PaymentIntentCancelParams;
import com.stripe.param.PaymentIntentCreateParams;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.Map;

/**
 * Stripe Java SDK adapter. Only PaymentIntent id, status, client secret,
 * and decline code leave this class — never card details.
 */
@Slf4j
@Service
public class StripePaymentClientImpl implements StripePaymentClient {

    static final String METADATA_ORDER_ID = "orderId";

    private final StripeClient stripeClient;
    private final StripeProperties stripeProperties;

    public StripePaymentClientImpl(StripeClient stripeClient, StripeProperties stripeProperties) {
        this.stripeClient = stripeClient;
        this.stripeProperties = stripeProperties;
    }

    @Override
    public StripePaymentIntent createPaymentIntent(BigInteger orderId, BigDecimal amount) {
        long cents = toMinorUnits(amount);
        try {
            PaymentIntentCreateParams params = PaymentIntentCreateParams.builder()
                    .setAmount(cents)
                    .setCurrency(stripeProperties.getCurrency())
                    .putMetadata(METADATA_ORDER_ID, orderId.toString())
                    .setAutomaticPaymentMethods(
                            PaymentIntentCreateParams.AutomaticPaymentMethods.builder()
                                    .setEnabled(true)
                                    .build())
                    .build();
            RequestOptions options = requestOptions("order-" + orderId);
            PaymentIntent paymentIntent = stripeClient.v1().paymentIntents().create(params, options);
            log.info("Created Stripe PaymentIntent for orderId={} paymentIntentId={}",
                    orderId, paymentIntent.getId());
            return toIntent(paymentIntent, paymentIntent.getClientSecret());
        } catch (StripeException exception) {
            log.error("Stripe PaymentIntent create failed for orderId={}", orderId, exception);
            throw StripeExceptionMapper.map(exception);
        }
    }

    @Override
    public StripePaymentIntent retrievePaymentIntent(String paymentIntentId) {
        try {
            PaymentIntent paymentIntent = stripeClient.v1().paymentIntents()
                    .retrieve(paymentIntentId, requestOptions(null));
            return toIntent(paymentIntent, null);
        } catch (StripeException exception) {
            log.error("Stripe PaymentIntent retrieve failed for paymentIntentId={}", paymentIntentId, exception);
            throw StripeExceptionMapper.map(exception);
        }
    }

    @Override
    public void cancelPaymentIntent(String paymentIntentId) {
        try {
            PaymentIntentCancelParams params = PaymentIntentCancelParams.builder().build();
            stripeClient.v1().paymentIntents().cancel(
                    paymentIntentId, params, requestOptions("cancel-" + paymentIntentId));
            log.info("Canceled Stripe PaymentIntent paymentIntentId={}", paymentIntentId);
        } catch (StripeException exception) {
            StripePaymentIntent current;
            try {
                current = retrievePaymentIntent(paymentIntentId);
            } catch (RuntimeException retrieveFailed) {
                log.error("Stripe PaymentIntent cancel failed for paymentIntentId={}", paymentIntentId, exception);
                throw StripeExceptionMapper.map(exception);
            }
            if ("canceled".equals(current.status()) || "succeeded".equals(current.status())) {
                log.info("Stripe PaymentIntent already terminal paymentIntentId={} status={}",
                        paymentIntentId, current.status());
                return;
            }
            log.error("Stripe PaymentIntent cancel failed for paymentIntentId={}", paymentIntentId, exception);
            throw StripeExceptionMapper.map(exception);
        }
    }

    @Override
    public void createRefund(String paymentIntentId, BigInteger orderId, String idempotencyKey) {
        try {
            com.stripe.param.RefundCreateParams params = com.stripe.param.RefundCreateParams.builder()
                    .setPaymentIntent(paymentIntentId)
                    .putMetadata(METADATA_ORDER_ID, orderId.toString())
                    .build();
            stripeClient.v1().refunds().create(params, requestOptions(idempotencyKey));
            log.info("Created Stripe refund for orderId={} paymentIntentId={}", orderId, paymentIntentId);
        } catch (StripeException exception) {
            log.error("Stripe refund failed for orderId={} paymentIntentId={}", orderId, paymentIntentId, exception);
            throw StripeExceptionMapper.map(exception);
        }
    }

    @Override
    public BigInteger orderIdFromPaymentIntent(String paymentIntentId) {
        try {
            PaymentIntent paymentIntent = stripeClient.v1().paymentIntents()
                    .retrieve(paymentIntentId, requestOptions(null));
            Map<String, String> metadata = paymentIntent.getMetadata();
            String raw = metadata == null ? null : metadata.get(METADATA_ORDER_ID);
            if (raw == null || raw.isBlank()) {
                return null;
            }
            return new BigInteger(raw);
        } catch (StripeException exception) {
            log.error("Stripe PaymentIntent metadata lookup failed for paymentIntentId={}",
                    paymentIntentId, exception);
            throw StripeExceptionMapper.map(exception);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private RequestOptions requestOptions(String idempotencyKey) {
        RequestOptions.RequestOptionsBuilder builder = RequestOptions.builder()
                .setConnectTimeout((int) stripeProperties.getConnectTimeout().toMillis())
                .setReadTimeout((int) stripeProperties.getReadTimeout().toMillis());
        if (idempotencyKey != null) {
            builder.setIdempotencyKey(idempotencyKey);
        }
        return builder.build();
    }

    private static StripePaymentIntent toIntent(PaymentIntent paymentIntent, String clientSecret) {
        return new StripePaymentIntent(
                paymentIntent.getId(),
                clientSecret,
                paymentIntent.getStatus(),
                declineCode(paymentIntent));
    }

    static String declineCode(PaymentIntent paymentIntent) {
        StripeError error = paymentIntent.getLastPaymentError();
        if (error == null) {
            return null;
        }
        if (error.getDeclineCode() != null && !error.getDeclineCode().isBlank()) {
            return error.getDeclineCode();
        }
        return error.getCode();
    }

    static long toMinorUnits(BigDecimal amount) {
        if (amount == null || amount.signum() < 0) {
            throw new IllegalArgumentException("Payment amount must be zero or positive");
        }
        return amount.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }
}
