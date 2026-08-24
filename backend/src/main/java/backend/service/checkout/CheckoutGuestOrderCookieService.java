package backend.service.checkout;

import backend.config.CheckoutProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;

/**
 * Binds a guest checkout to the browser that placed the order.
 * <p>
 * Confirm is {@code permitAll}; without this cookie any caller who guessed an
 * {@code orderId} could confirm or cancel a guest payment. The cookie carries a
 * random transport token; only its SHA-256 hash is stored on the order.
 * </p>
 */
@Service
public class CheckoutGuestOrderCookieService {

    private final CheckoutProperties checkoutProperties;

    public CheckoutGuestOrderCookieService(CheckoutProperties checkoutProperties) {
        this.checkoutProperties = checkoutProperties;
    }

    /**
     * Writes the guest checkout access token after {@code placeOrder}.
     *
     * @param transportToken unhashed token for the HttpOnly cookie
     * @param response       HTTP response that receives {@code Set-Cookie}
     */
    public void writeToken(String transportToken, HttpServletResponse response) {
        Duration ttl = Duration.ofDays(checkoutProperties.getGuestOrderTtlDays());
        boolean secure = Boolean.TRUE.equals(checkoutProperties.getGuestOrderCookieSecure());
        ResponseCookie cookie = ResponseCookie.from(checkoutProperties.getGuestOrderCookieName(), transportToken)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Lax")
                .path("/")
                .maxAge(ttl)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    /**
     * @return transport token from the guest checkout cookie, if present
     */
    public Optional<String> readToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        String cookieName = checkoutProperties.getGuestOrderCookieName();
        return Arrays.stream(cookies)
                .filter(cookie -> cookieName.equals(cookie.getName()))
                .map(Cookie::getValue)
                .filter(value -> value != null && !value.isBlank())
                .findFirst();
    }
}
