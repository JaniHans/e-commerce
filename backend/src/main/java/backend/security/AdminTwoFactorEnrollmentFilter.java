package backend.security;

import backend.config.SecurityProperties;
import backend.enums.Role;
import backend.exception.AdminTwoFactorRequiredException;
import backend.repository.TwoFactorCredentialRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

/**
 * Blocks {@code /api/admin/**} for {@code ADMIN} callers who have not finished TOTP enrollment.
 * <p>
 * Runs after authorization so anonymous callers still receive 401 and {@code USER} still
 * receives 403. {@code /api/account/2fa/**} is outside this path, so enrollment stays possible.
 * </p>
 */
public class AdminTwoFactorEnrollmentFilter extends OncePerRequestFilter {

    private static final String ADMIN_API_PREFIX = "/api/admin/";

    private final SecurityProperties securityProperties;
    private final TwoFactorCredentialRepository twoFactorCredentialRepository;
    private final ObjectMapper objectMapper;

    public AdminTwoFactorEnrollmentFilter(
            SecurityProperties securityProperties,
            TwoFactorCredentialRepository twoFactorCredentialRepository,
            ObjectMapper objectMapper) {
        this.securityProperties = securityProperties;
        this.twoFactorCredentialRepository = twoFactorCredentialRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        if (!Boolean.TRUE.equals(securityProperties.getAdmin2faRequired())
                || !isAdminApi(request.getRequestURI())) {
            filterChain.doFilter(request, response);
            return;
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() || !hasAdminAuthority(authentication)) {
            filterChain.doFilter(request, response);
            return;
        }
        UUID userId = subjectOf(authentication);
        if (userId != null && twoFactorCredentialRepository.existsByUserIdAndEnabledTrue(userId)) {
            filterChain.doFilter(request, response);
            return;
        }
        writeRequired(response);
    }

    private static boolean isAdminApi(String uri) {
        return uri != null && (uri.equals("/api/admin") || uri.startsWith(ADMIN_API_PREFIX));
    }

    private static boolean hasAdminAuthority(Authentication authentication) {
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            if (Role.ADMIN.name().equals(authority.getAuthority())) {
                return true;
            }
        }
        return false;
    }

    private static UUID subjectOf(Authentication authentication) {
        String subject = null;
        if (authentication instanceof JwtAuthenticationToken jwtAuth) {
            subject = jwtAuth.getToken().getSubject();
        } else if (authentication.getPrincipal() instanceof Jwt jwt) {
            subject = jwt.getSubject();
        }
        if (subject == null || subject.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(subject);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private void writeRequired(HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), Map.of(
                "type", "about:blank",
                "title", "Admin two-factor enrollment required",
                "status", HttpStatus.FORBIDDEN.value(),
                "detail", new AdminTwoFactorRequiredException().getLocalizedMessage(),
                "code", AdminTwoFactorRequiredException.CODE));
    }
}
