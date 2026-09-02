package backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import backend.dto.login.user.RefreshTokenDto;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletResponse;

class AuthCookieServiceTest {

    @Test
    void addCookieFollowsConfiguredSecureFlagWhenFalse() {
        AuthCookieService service = AuthCookieTestSupport.withSecure(false);
        MockHttpServletResponse response = new MockHttpServletResponse();

        service.addCookieForTheBrowser(new RefreshTokenDto("refresh-token", Duration.ofDays(7)), response);

        Cookie cookie = response.getCookie("refresh");
        assertThat(cookie).isNotNull();
        assertThat(cookie.getSecure()).isFalse();
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getValue()).isEqualTo("refresh-token");
    }

    @Test
    void addCookieFollowsConfiguredSecureFlagWhenTrue() {
        AuthCookieService service = AuthCookieTestSupport.withSecure(true);
        MockHttpServletResponse response = new MockHttpServletResponse();

        service.addCookieForTheBrowser(new RefreshTokenDto("refresh-token", Duration.ofDays(7)), response);

        Cookie cookie = response.getCookie("refresh");
        assertThat(cookie).isNotNull();
        assertThat(cookie.getSecure()).isTrue();
        assertThat(cookie.isHttpOnly()).isTrue();
    }

    @Test
    void removeCookieFollowsConfiguredSecureFlag() {
        AuthCookieService service = AuthCookieTestSupport.withSecure(true);
        jakarta.servlet.http.HttpServletResponse response = mock(jakarta.servlet.http.HttpServletResponse.class);

        service.removeCookieForTheBrowser(response);

        ArgumentCaptor<Cookie> captor = ArgumentCaptor.forClass(Cookie.class);
        verify(response).addCookie(captor.capture());
        assertThat(captor.getValue().getSecure()).isTrue();
        assertThat(captor.getValue().getMaxAge()).isZero();
    }
}
