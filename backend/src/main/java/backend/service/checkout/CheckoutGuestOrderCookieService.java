package backend.service.checkout;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

import java.math.BigInteger;
import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;

/**
 * Binds a guest checkout to the browser that placed the order.
 * <p>
 * Confirm is {@code permitAll}; without this cookie any caller who guessed an
 * {@code orderId} could confirm or cancel a guest payment.
 * </p>
 */
@Service
public class CheckoutGuestOrderCookieService {

    public static final String COOKIE_NAME = "checkout_guest_order";

    static final Duration COOKIE_TTL = Duration.ofDays(2);

    /**
     * Writes the pending guest order id after {@code placeOrder}.
     */
    public void writeOrderCookie(BigInteger orderId, HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from(COOKIE_NAME, orderId.toString())
                .httpOnly(true)
                .secure(false)
                .sameSite("Lax")
                .path("/")
                .maxAge(COOKIE_TTL)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    /**
     * @return order id from the guest checkout cookie, if present and numeric
     */
    public Optional<BigInteger> readOrderId(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        return Arrays.stream(cookies)
                .filter(cookie -> COOKIE_NAME.equals(cookie.getName()))
                .map(Cookie::getValue)
                .filter(value -> value != null && !value.isBlank())
                .findFirst()
                .flatMap(CheckoutGuestOrderCookieService::parseOrderId);
    }

    private static Optional<BigInteger> parseOrderId(String raw) {
        try {
            return Optional.of(new BigInteger(raw.trim()));
        } catch (NumberFormatException exception) {
            return Optional.empty();
        }
    }
}
