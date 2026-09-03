package backend.security;

import backend.config.RateLimitProperties;
import backend.exception.RateLimitExceededException;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * In-memory token-bucket limiter applied by route class.
 * <p>
 * Sits in the security chain after JWT parsing and before authorization so
 * unauthenticated floods never reach controllers, while authenticated writes
 * can be keyed by user id. Address keys ignore client {@code X-Forwarded-*}
 * unless the TCP peer is a configured trusted proxy. Stripe webhooks are
 * excluded. Bucket state is per JVM instance.
 * </p>
 */
public class RateLimitFilter extends OncePerRequestFilter {

    private static final String STRIPE_WEBHOOK_PATH = "/api/payments/webhooks/stripe";

    private final RateLimitProperties properties;
    private final JsonMapper jsonMapper;
    private final ClientAddressResolver clientAddressResolver;
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    public RateLimitFilter(RateLimitProperties properties, JsonMapper jsonMapper) {
        this.properties = properties;
        this.jsonMapper = jsonMapper;
        this.clientAddressResolver = new ClientAddressResolver(properties);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!Boolean.TRUE.equals(properties.getEnabled())) {
            return true;
        }
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }
        String path = requestPath(request);
        return isActuator(path) || isStripeWebhook(request.getMethod(), path);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String path = requestPath(request);
        RouteClass routeClass = classify(request.getMethod(), path);
        RateLimitProperties.BucketSpec spec = specFor(routeClass);
        String clientKey = clientKey(routeClass, request);
        Bucket bucket = buckets.computeIfAbsent(routeClass.name() + ":" + clientKey, ignored -> newBucket(spec));
        ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
        if (probe.isConsumed()) {
            filterChain.doFilter(request, response);
            return;
        }
        long retryAfter = Math.max(1L, TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill()));
        writeTooManyRequests(response, new RateLimitExceededException(retryAfter));
    }

    private RateLimitProperties.BucketSpec specFor(RouteClass routeClass) {
        return switch (routeClass) {
            case AUTH -> properties.getAuth();
            case CONTACT -> properties.getContact();
            case SUGGESTIONS -> properties.getSuggestions();
            case CATALOG -> properties.getCatalog();
            case WRITE -> properties.getWrite();
        };
    }

    private static Bucket newBucket(RateLimitProperties.BucketSpec spec) {
        Duration period = spec.getRefillPeriod();
        Bandwidth limit = Bandwidth.builder()
                .capacity(spec.getCapacity())
                .refillGreedy(spec.getRefillTokens(), period)
                .build();
        return Bucket.builder().addLimit(limit).build();
    }

    private String clientKey(RouteClass routeClass, HttpServletRequest request) {
        if (routeClass == RouteClass.WRITE) {
            String userId = authenticatedUserId();
            if (userId != null) {
                return "user:" + userId;
            }
        }
        return "addr:" + clientAddressResolver.resolve(request);
    }

    private static String authenticatedUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwtAuth) || !jwtAuth.isAuthenticated()) {
            return null;
        }
        String subject = jwtAuth.getToken().getSubject();
        if (subject == null || subject.isBlank()) {
            return null;
        }
        return subject;
    }

    private static RouteClass classify(String method, String path) {
        if (isAuth(path)) {
            return RouteClass.AUTH;
        }
        if (isContact(method, path)) {
            return RouteClass.CONTACT;
        }
        if (isSuggestions(path)) {
            return RouteClass.SUGGESTIONS;
        }
        if (isCatalogRead(method, path) || isSafeMethod(method)) {
            return RouteClass.CATALOG;
        }
        return RouteClass.WRITE;
    }

    private static boolean isAuth(String path) {
        return "/api/auth".equals(path) || path.startsWith("/api/auth/");
    }

    private static boolean isContact(String method, String path) {
        return HttpMethod.POST.matches(method)
                && ("/api/contact".equals(path) || "/api/contact/".equals(path));
    }

    private static boolean isSuggestions(String path) {
        return "/api/products/suggestions".equals(path) || path.startsWith("/api/products/suggestions/");
    }

    private static boolean isCatalogRead(String method, String path) {
        return isSafeMethod(method)
                && (path.startsWith("/api/products") || path.startsWith("/api/categories"));
    }

    private static boolean isSafeMethod(String method) {
        return HttpMethod.GET.matches(method) || HttpMethod.HEAD.matches(method);
    }

    private static boolean isStripeWebhook(String method, String path) {
        return HttpMethod.POST.matches(method)
                && (STRIPE_WEBHOOK_PATH.equals(path) || path.startsWith(STRIPE_WEBHOOK_PATH + "/"));
    }

    private static boolean isActuator(String path) {
        return "/actuator/health".equals(path) || path.startsWith("/actuator/");
    }

    private static String requestPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String context = request.getContextPath();
        if (context != null && !context.isEmpty() && uri.startsWith(context)) {
            return uri.substring(context.length());
        }
        return uri;
    }

    private void writeTooManyRequests(HttpServletResponse response, RateLimitExceededException ex)
            throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(ex.getRetryAfterSeconds()));
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "about:blank");
        body.put("title", "Too many requests");
        body.put("status", HttpStatus.TOO_MANY_REQUESTS.value());
        body.put("detail", ex.getLocalizedMessage());
        body.put("retryAfter", ex.getRetryAfterSeconds());
        jsonMapper.writeValue(response.getOutputStream(), body);
    }

    enum RouteClass {
        AUTH,
        CONTACT,
        SUGGESTIONS,
        CATALOG,
        WRITE
    }
}
