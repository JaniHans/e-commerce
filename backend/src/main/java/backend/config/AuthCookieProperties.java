package backend.config;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Refresh-cookie transport flags. Secure is env-driven so Compose HTTPS and
 * host-dev HTTP can share the same code path.
 * <p>
 * Bound from {@code app.auth.*}, typically {@code AUTH_REFRESH_COOKIE_SECURE}.
 * </p>
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.auth")
public class AuthCookieProperties {

    /** Cookie Secure flag. False for local HTTP; true behind HTTPS. */
    @NotNull
    private Boolean refreshCookieSecure;
}
