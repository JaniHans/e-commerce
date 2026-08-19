/**
 * Maps Stripe decline_code and backend ProblemDetail.code to the same shopper messages.
 */
const PAYMENT_MESSAGES: Record<string, string> = {
    insufficient_funds: "Your card has insufficient funds",
    INSUFFICIENT_FUNDS: "Your card has insufficient funds",
    invalid_number: "Your card number is invalid",
    incorrect_number: "Your card number is invalid",
    INVALID_CARD: "Your card number is invalid",
    expired_card: "Your card has expired",
    EXPIRED_CARD: "Your card has expired",
    GATEWAY_TIMEOUT: "Payment gateway timed out. Please try again",
    PAYMENT_INCOMPLETE: "Payment was not completed",
};

/**
 * @param stripeDeclineCode - Stripe.js `error.decline_code`
 * @param backendCode - RFC 9457 ProblemDetail `code`
 * @param fallback - generic message when the code is unknown
 */
export function paymentErrorMessage(
    stripeDeclineCode?: string | null,
    backendCode?: string | null,
    fallback?: string | null,
): string {
    if (stripeDeclineCode && PAYMENT_MESSAGES[stripeDeclineCode]) {
        return PAYMENT_MESSAGES[stripeDeclineCode];
    }
    if (backendCode && PAYMENT_MESSAGES[backendCode]) {
        return PAYMENT_MESSAGES[backendCode];
    }
    return fallback?.trim() || "Payment was not completed";
}
