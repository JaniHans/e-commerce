package backend.service.payment;

/**
 * Maps Stripe decline codes and timeout failures to stable ProblemDetail {@code code} values.
 * <p>
 * Never includes PAN, CVC, or Stripe customer PII.
 * </p>
 */
public final class PaymentDeclineMapper {

    public static final String INSUFFICIENT_FUNDS = "INSUFFICIENT_FUNDS";
    public static final String INVALID_CARD = "INVALID_CARD";
    public static final String EXPIRED_CARD = "EXPIRED_CARD";
    public static final String GATEWAY_TIMEOUT = "GATEWAY_TIMEOUT";
    public static final String PAYMENT_FAILED = "PAYMENT_FAILED";
    public static final String PAYMENT_INCOMPLETE = "PAYMENT_INCOMPLETE";
    public static final String PAYMENT_UNAVAILABLE = "PAYMENT_UNAVAILABLE";

    private PaymentDeclineMapper() {
    }

    /**
     * @param stripeDeclineCode Stripe {@code decline_code} or {@code code}
     * @return application error code
     */
    public static String toCode(String stripeDeclineCode) {
        if (stripeDeclineCode == null || stripeDeclineCode.isBlank()) {
            return PAYMENT_FAILED;
        }
        return switch (stripeDeclineCode) {
            case "insufficient_funds" -> INSUFFICIENT_FUNDS;
            case "invalid_number", "incorrect_number" -> INVALID_CARD;
            case "expired_card" -> EXPIRED_CARD;
            default -> PAYMENT_FAILED;
        };
    }

    /**
     * Shopper-facing copy for a mapped code. Safe to show in the UI.
     *
     * @param code application code from {@link #toCode(String)}
     * @return message without card details
     */
    public static String userMessage(String code) {
        if (code == null) {
            return "Payment was not completed";
        }
        return switch (code) {
            case INSUFFICIENT_FUNDS -> "Your card has insufficient funds";
            case INVALID_CARD -> "Your card number is invalid";
            case EXPIRED_CARD -> "Your card has expired";
            case GATEWAY_TIMEOUT -> "Payment gateway timed out. Please try again";
            case PAYMENT_INCOMPLETE -> "Payment was not completed";
            default -> "Payment was not completed";
        };
    }
}
