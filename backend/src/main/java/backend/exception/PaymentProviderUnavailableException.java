package backend.exception;

import backend.service.payment.PaymentDeclineMapper;

/**
 * Raised when the Stripe API cannot be reached or returns an unexpected error.
 */
public class PaymentProviderUnavailableException extends RuntimeException {

    private final String code;

    public PaymentProviderUnavailableException(String message) {
        this(PaymentDeclineMapper.PAYMENT_UNAVAILABLE, message, null);
    }

    public PaymentProviderUnavailableException(String message, Throwable cause) {
        this(PaymentDeclineMapper.PAYMENT_UNAVAILABLE, message, cause);
    }

    public PaymentProviderUnavailableException(String code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
