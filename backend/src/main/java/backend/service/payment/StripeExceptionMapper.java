package backend.service.payment;

import backend.exception.PaymentAuthorizationFailedException;
import backend.exception.PaymentProviderUnavailableException;
import com.stripe.exception.ApiConnectionException;
import com.stripe.exception.CardException;
import com.stripe.exception.StripeException;

/**
 * Maps Stripe SDK failures to HTTP problem codes without exposing card data.
 */
public final class StripeExceptionMapper {

    private StripeExceptionMapper() {
    }

    /**
     * @param exception Stripe SDK exception
     * @return payment authorization or gateway exception
     */
    public static RuntimeException map(StripeException exception) {
        if (exception instanceof ApiConnectionException) {
            return new PaymentProviderUnavailableException(
                    PaymentDeclineMapper.GATEWAY_TIMEOUT,
                    PaymentDeclineMapper.userMessage(PaymentDeclineMapper.GATEWAY_TIMEOUT),
                    exception);
        }
        if (exception instanceof CardException cardException) {
            String code = PaymentDeclineMapper.toCode(firstNonBlank(
                    cardException.getDeclineCode(),
                    cardException.getCode()));
            return new PaymentAuthorizationFailedException(code, PaymentDeclineMapper.userMessage(code));
        }
        return new PaymentProviderUnavailableException(
                PaymentDeclineMapper.PAYMENT_UNAVAILABLE,
                "Payment service unavailable",
                exception);
    }

    private static String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first;
        }
        return second;
    }
}
