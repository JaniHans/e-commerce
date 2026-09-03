package backend.security;

import backend.config.RateLimitProperties;
import org.apache.catalina.connector.Request;
import org.apache.catalina.connector.Response;
import org.apache.catalina.valves.ValveBase;
import org.apache.tomcat.util.http.MimeHeaders;

import jakarta.servlet.ServletException;
import java.io.IOException;

/**
 * Drops client-supplied forwarded headers unless the TCP peer is a trusted proxy.
 * <p>
 * Runs in the Tomcat pipeline before Spring's {@code ForwardedHeaderFilter}, so
 * published {@code :8080} cannot spoof {@code X-Forwarded-For} / {@code X-Forwarded-Proto}.
 * Nginx on the Compose network remains trusted via {@code APP_RATE_LIMIT_TRUSTED_PROXIES}.
 * </p>
 */
public class StripUntrustedForwardedHeadersValve extends ValveBase {

    private static final String[] FORWARDED_HEADERS = {
            "Forwarded",
            "X-Forwarded-For",
            "X-Forwarded-Host",
            "X-Forwarded-Port",
            "X-Forwarded-Prefix",
            "X-Forwarded-Proto",
            "X-Real-IP"
    };

    private final TrustedProxyMatcher trustedProxies;

    public StripUntrustedForwardedHeadersValve(RateLimitProperties properties) {
        this.trustedProxies = new TrustedProxyMatcher(properties.getTrustedProxies());
        setAsyncSupported(true);
    }

    @Override
    public void invoke(Request request, Response response) throws IOException, ServletException {
        if (!trustedProxies.matches(request.getRemoteAddr())) {
            MimeHeaders headers = request.getCoyoteRequest().getMimeHeaders();
            for (String name : FORWARDED_HEADERS) {
                headers.removeHeader(name);
            }
        }
        getNext().invoke(request, response);
    }
}
