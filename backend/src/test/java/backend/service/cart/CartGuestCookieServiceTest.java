package backend.service.cart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.config.CartProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpHeaders;

class CartGuestCookieServiceTest {

    private CartProperties cartProperties;
    private CartGuestCookieService service;

    @BeforeEach
    void setUp() {
        cartProperties = new CartProperties();
        cartProperties.setGuestCookieName("custom_guest_cart");
        cartProperties.setGuestTtlDays(7);
        cartProperties.setGuestCookieSecure(false);
        service = new CartGuestCookieService(cartProperties);
    }

    @Test
    void writeGuestCookieOmitsSecureWhenConfiguredFalse() {
        HttpServletResponse response = mock(HttpServletResponse.class);
        UUID token = UUID.randomUUID();

        service.writeGuestCookie(token, response);

        ArgumentCaptor<String> headerCaptor = ArgumentCaptor.forClass(String.class);
        verify(response).addHeader(org.mockito.ArgumentMatchers.eq(HttpHeaders.SET_COOKIE), headerCaptor.capture());
        assertThat(headerCaptor.getValue()).doesNotContain("Secure");
    }

    @Test
    void writeGuestCookieSetsSecureWhenConfiguredTrue() {
        cartProperties.setGuestCookieSecure(true);
        HttpServletResponse response = mock(HttpServletResponse.class);
        UUID token = UUID.randomUUID();

        service.writeGuestCookie(token, response);

        ArgumentCaptor<String> headerCaptor = ArgumentCaptor.forClass(String.class);
        verify(response).addHeader(org.mockito.ArgumentMatchers.eq(HttpHeaders.SET_COOKIE), headerCaptor.capture());
        assertThat(headerCaptor.getValue()).contains("Secure");
    }

    @Test
    void writeGuestCookieUsesConfiguredCookieName() {
        HttpServletResponse response = mock(HttpServletResponse.class);
        UUID token = UUID.randomUUID();

        service.writeGuestCookie(token, response);

        ArgumentCaptor<String> headerCaptor = ArgumentCaptor.forClass(String.class);
        verify(response).addHeader(org.mockito.ArgumentMatchers.eq(HttpHeaders.SET_COOKIE), headerCaptor.capture());
        assertThat(headerCaptor.getValue()).startsWith("custom_guest_cart=");
        assertThat(headerCaptor.getValue()).contains(token.toString());
    }

    @Test
    void resolveGuestTokenReadsConfiguredCookieName() {
        UUID token = UUID.randomUUID();
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader(cartProperties.getGuestCookieName())).thenReturn(null);
        when(request.getCookies()).thenReturn(new Cookie[]{
                new Cookie("unrelated_cookie", UUID.randomUUID().toString()),
                new Cookie("custom_guest_cart", token.toString())
        });

        Optional<UUID> resolved = service.resolveGuestToken(request);

        assertThat(resolved).contains(token);
    }
}
