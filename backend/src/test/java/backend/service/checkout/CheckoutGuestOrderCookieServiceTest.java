package backend.service.checkout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import backend.config.CheckoutProperties;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;

class CheckoutGuestOrderCookieServiceTest {

    @Test
    void writeTokenOmitsSecureWhenConfiguredFalse() {
        CheckoutGuestOrderCookieService service = new CheckoutGuestOrderCookieService(properties(false));
        MockHttpServletResponse response = new MockHttpServletResponse();

        service.writeToken("guest-token", response);

        String header = response.getHeader(HttpHeaders.SET_COOKIE);
        assertThat(header).startsWith("checkout_guest_order=guest-token");
        assertThat(header).doesNotContain("Secure");
    }

    @Test
    void writeTokenSetsSecureWhenConfiguredTrue() {
        CheckoutGuestOrderCookieService service = new CheckoutGuestOrderCookieService(properties(true));
        jakarta.servlet.http.HttpServletResponse response = mock(jakarta.servlet.http.HttpServletResponse.class);

        service.writeToken("guest-token", response);

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(response).addHeader(org.mockito.ArgumentMatchers.eq(HttpHeaders.SET_COOKIE), captor.capture());
        assertThat(captor.getValue()).contains("Secure");
    }

    private static CheckoutProperties properties(boolean secure) {
        CheckoutProperties properties = new CheckoutProperties();
        properties.setAllowedCountries(List.of("EE"));
        properties.setShippingStandardAmount(new BigDecimal("4.90"));
        properties.setShippingExpressAmount(new BigDecimal("9.90"));
        properties.setGuestOrderCookieName("checkout_guest_order");
        properties.setGuestOrderTtlDays(2);
        properties.setGuestOrderCookieSecure(secure);
        return properties;
    }
}
