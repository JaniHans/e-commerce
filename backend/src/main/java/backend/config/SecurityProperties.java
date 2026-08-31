package backend.config;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Application-wide security flags that are not JWT or OAuth client settings.
 * <p>
 * Bound from {@code app.security.*}.
 * </p>
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.security")
public class SecurityProperties {

    /**
     * When {@code true}, principals with {@code ADMIN} must complete TOTP enrollment before
     * {@code /api/admin/**} is usable. {@code /api/account/2fa/**} stays reachable so they can enrol.
     */
    @NotNull
    private Boolean admin2faRequired = Boolean.TRUE;
}
