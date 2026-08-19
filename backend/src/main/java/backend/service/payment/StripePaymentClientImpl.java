package backend.service.payment;

import backend.config.StripeProperties;
import backend.exception.PaymentProviderUnavailableException;
import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.net.RequestOptions;
import com.stripe.param.PaymentIntentCreateParams;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;

/**
 * Stripe Java SDK adapter. Only PaymentIntent id, status, and client secret
 * leave this class — never card details.
 */
@Slf4j
@Service
public class StripePaymentClientImpl implements StripePaymentClient {

    static final String METADATA_ORDER_ID = "orderId";

    private final StripeClient stripeClient;
    private final StripeProperties stripeProperties;

    public StripePaymentClientImpl(StripeProperties stripeProperties) {
        this.stripeProperties = stripeProperties;
        this.stripeClient = new StripeClient(stripeProperties.getSecretKey());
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
            RequestOptions options = RequestOptions.builder()
                    .setIdempotencyKey("order-" + orderId)
                    .build();
            PaymentIntent paymentIntent = stripeClient.v1().paymentIntents().create(params, options);
            log.info("Created Stripe PaymentIntent for orderId={} paymentIntentId={}",
                    orderId, paymentIntent.getId());
            return new StripePaymentIntent(
                    paymentIntent.getId(),
                    paymentIntent.getClientSecret(),
                    paymentIntent.getStatus());
        } catch (StripeException exception) {
            log.error("Stripe PaymentIntent create failed for orderId={}", orderId, exception);
            throw new PaymentProviderUnavailableException("Payment service unavailable", exception);
        }
    }

    @Override
    public StripePaymentIntent retrievePaymentIntent(String paymentIntentId) {
        try {
            PaymentIntent paymentIntent = stripeClient.v1().paymentIntents().retrieve(paymentIntentId);
            return new StripePaymentIntent(
                    paymentIntent.getId(),
                    null,
                    paymentIntent.getStatus());
        } catch (StripeException exception) {
            log.error("Stripe PaymentIntent retrieve failed for paymentIntentId={}", paymentIntentId, exception);
            throw new PaymentProviderUnavailableException("Payment service unavailable", exception);
        }
    }

    static long toMinorUnits(BigDecimal amount) {
        if (amount == null || amount.signum() < 0) {
            throw new IllegalArgumentException("Payment amount must be zero or positive");
        }
        return amount.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }
}
