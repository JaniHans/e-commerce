package backend.service.cart;

import backend.config.CartProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

/**
 * Guest cart identity cookie helpers (HttpOnly, Secure, SameSite=Lax).
 * <p>
 * Mirrors {@link backend.service.AuthCookieService} transport style without logging raw tokens.
 * </p>
 */
@Service
public class CartGuestCookieService {

    public static final String GUEST_TOKEN_HEADER = "X-Cart-Guest";

    private final CartProperties cartProperties;

    public CartGuestCookieService(CartProperties cartProperties) {
        this.cartProperties = cartProperties;
    }

    public Optional<UUID> resolveGuestToken(HttpServletRequest request) {
        String header = request.getHeader(GUEST_TOKEN_HEADER);
        if (header != null && !header.isBlank()) {
            return parseUuid(header.trim());
        }
        return readCookieValue(request).flatMap(this::parseUuid);
    }

    public void writeGuestCookie(UUID guestToken, HttpServletResponse response) {
        Duration ttl = Duration.ofDays(cartProperties.getGuestTtlDays());
        // Secure=false matches AuthCookieService so local HTTP (localhost) can receive the cookie.
        ResponseCookie cookie = ResponseCookie.from(cartProperties.getGuestCookieName(), guestToken.toString())
                .httpOnly(true)
                .secure(false)
                .sameSite("Lax")
                .path("/")
                .maxAge(ttl)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    public void clearGuestCookie(HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from(cartProperties.getGuestCookieName(), "")
                .httpOnly(true)
                .secure(false)
                .sameSite("Lax")
                .path("/")
                .maxAge(0)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private Optional<String> readCookieValue(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        String cookieName = cartProperties.getGuestCookieName();
        return Arrays.stream(cookies)
                .filter(cookie -> cookieName.equals(cookie.getName()))
                .map(Cookie::getValue)
                .filter(value -> value != null && !value.isBlank())
                .findFirst();
    }

    private Optional<UUID> parseUuid(String raw) {
        try {
            return Optional.of(UUID.fromString(raw));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
