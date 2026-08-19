package backend.exception;

import backend.service.payment.PaymentDeclineMapper;

/**
 * Raised when Stripe reports that the PaymentIntent is not succeeded.
 */
public class PaymentAuthorizationFailedException extends RuntimeException {

    private final String code;

    public PaymentAuthorizationFailedException(String message) {
        this(PaymentDeclineMapper.PAYMENT_FAILED, message);
    }

    public PaymentAuthorizationFailedException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
