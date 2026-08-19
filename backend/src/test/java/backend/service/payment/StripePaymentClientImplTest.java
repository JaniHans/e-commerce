package backend.service.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class StripePaymentClientImplTest {

    @Test
    void toMinorUnitsConvertsEuroToCents() {
        assertThat(StripePaymentClientImpl.toMinorUnits(new BigDecimal("23.90"))).isEqualTo(2390L);
        assertThat(StripePaymentClientImpl.toMinorUnits(new BigDecimal("4.90"))).isEqualTo(490L);
        assertThat(StripePaymentClientImpl.toMinorUnits(BigDecimal.ZERO)).isEqualTo(0L);
    }

    @Test
    void toMinorUnitsRejectsNegativeAmount() {
        assertThatThrownBy(() -> StripePaymentClientImpl.toMinorUnits(new BigDecimal("-0.01")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
