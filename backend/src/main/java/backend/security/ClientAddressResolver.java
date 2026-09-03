package backend.security;

import backend.config.RateLimitProperties;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletRequestWrapper;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Client address for rate-limit keys.
 * <p>
 * Forwarded headers ({@code X-Real-IP}, {@code X-Forwarded-For}) are used only
 * when the TCP peer is a configured trusted proxy (Compose nginx). Direct hits
 * on published {@code :8080} keep the connecting address.
 * </p>
 */
final class ClientAddressResolver {

    private final TrustedProxyMatcher trustedProxies;

    ClientAddressResolver(RateLimitProperties properties) {
        this.trustedProxies = new TrustedProxyMatcher(properties.getTrustedProxies());
    }

    String resolve(HttpServletRequest request) {
        String peer = tcpPeer(request);
        if (trustedProxies.matches(peer)) {
            String forwarded = forwardedClientIp(request);
            if (forwarded != null) {
                return forwarded;
            }
        }
        if (peer == null || peer.isBlank()) {
            return "unknown";
        }
        return peer;
    }

    static String tcpPeer(HttpServletRequest request) {
        ServletRequest current = request;
        while (current instanceof ServletRequestWrapper wrapper) {
            current = wrapper.getRequest();
        }
        if (current instanceof HttpServletRequest http) {
            return http.getRemoteAddr();
        }
        return request.getRemoteAddr();
    }

    private static String forwardedClientIp(HttpServletRequest request) {
        String realIp = firstHeaderValue(request.getHeader("X-Real-IP"));
        if (realIp != null) {
            return realIp;
        }
        return rightmostForwardedFor(request.getHeader("X-Forwarded-For"));
    }

    private static String firstHeaderValue(String header) {
        if (header == null || header.isBlank()) {
            return null;
        }
        return header.trim();
    }

    /**
     * Closest hop when a proxy still appends. Nginx in this stack overwrites
     * the header with a single {@code $remote_addr}, so that is the only token.
     */
    static String rightmostForwardedFor(String header) {
        if (header == null || header.isBlank()) {
            return null;
        }
        String[] parts = header.split(",");
        for (int i = parts.length - 1; i >= 0; i--) {
            String token = parts[i].trim();
            if (!token.isEmpty()) {
                return token;
            }
        }
        return null;
    }
}
