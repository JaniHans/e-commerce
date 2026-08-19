package backend.service.payment;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PaymentDeclineMapperTest {

    @Test
    void mapsKnownStripeDeclineCodes() {
        assertThat(PaymentDeclineMapper.toCode("insufficient_funds")).isEqualTo(PaymentDeclineMapper.INSUFFICIENT_FUNDS);
        assertThat(PaymentDeclineMapper.toCode("invalid_number")).isEqualTo(PaymentDeclineMapper.INVALID_CARD);
        assertThat(PaymentDeclineMapper.toCode("incorrect_number")).isEqualTo(PaymentDeclineMapper.INVALID_CARD);
        assertThat(PaymentDeclineMapper.toCode("expired_card")).isEqualTo(PaymentDeclineMapper.EXPIRED_CARD);
    }

    @Test
    void unknownOrBlankMapsToPaymentFailed() {
        assertThat(PaymentDeclineMapper.toCode(null)).isEqualTo(PaymentDeclineMapper.PAYMENT_FAILED);
        assertThat(PaymentDeclineMapper.toCode(" ")).isEqualTo(PaymentDeclineMapper.PAYMENT_FAILED);
        assertThat(PaymentDeclineMapper.toCode("generic_decline")).isEqualTo(PaymentDeclineMapper.PAYMENT_FAILED);
    }

    @Test
    void userMessagesDoNotIncludeCardData() {
        assertThat(PaymentDeclineMapper.userMessage(PaymentDeclineMapper.INSUFFICIENT_FUNDS))
                .isEqualTo("Your card has insufficient funds");
        assertThat(PaymentDeclineMapper.userMessage(PaymentDeclineMapper.INVALID_CARD))
                .isEqualTo("Your card number is invalid");
        assertThat(PaymentDeclineMapper.userMessage(PaymentDeclineMapper.EXPIRED_CARD))
                .isEqualTo("Your card has expired");
        assertThat(PaymentDeclineMapper.userMessage(PaymentDeclineMapper.GATEWAY_TIMEOUT))
                .isEqualTo("Payment gateway timed out. Please try again");
        assertThat(PaymentDeclineMapper.userMessage(PaymentDeclineMapper.PAYMENT_INCOMPLETE))
                .isEqualTo("Payment was not completed");
        assertThat(PaymentDeclineMapper.userMessage(PaymentDeclineMapper.PAYMENT_FAILED))
                .isEqualTo("Payment was not completed");
    }
}
