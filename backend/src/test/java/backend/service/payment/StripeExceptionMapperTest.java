package backend.service.payment;

import static org.assertj.core.api.Assertions.assertThat;

import backend.exception.PaymentAuthorizationFailedException;
import backend.exception.PaymentProviderUnavailableException;
import com.stripe.exception.ApiConnectionException;
import com.stripe.exception.CardException;
import org.junit.jupiter.api.Test;

class StripeExceptionMapperTest {

    @Test
    void apiConnectionMapsToGatewayTimeout() {
        RuntimeException mapped = StripeExceptionMapper.map(
                new ApiConnectionException("timed out", new java.net.SocketTimeoutException("read timed out")));
        assertThat(mapped).isInstanceOf(PaymentProviderUnavailableException.class);
        assertThat(((PaymentProviderUnavailableException) mapped).getCode())
                .isEqualTo(PaymentDeclineMapper.GATEWAY_TIMEOUT);
    }

    @Test
    void cardExceptionMapsDeclineCode() {
        CardException cardException = new CardException(
                "Your card has insufficient funds.",
                "req_1",
                "card_declined",
                null,
                "insufficient_funds",
                "ch_1",
                402,
                null);
        RuntimeException mapped = StripeExceptionMapper.map(cardException);
        assertThat(mapped).isInstanceOf(PaymentAuthorizationFailedException.class);
        assertThat(((PaymentAuthorizationFailedException) mapped).getCode())
                .isEqualTo(PaymentDeclineMapper.INSUFFICIENT_FUNDS);
    }
}
