package backend.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Guest cart cookie name and TTL for anonymous shopping carts.
 * <p>
 * Bound from {@code app.cart.*} (see {@code application.properties}), typically via
 * {@code CART_GUEST_COOKIE_NAME} and {@code CART_GUEST_TTL_DAYS}. No cookie name is
 * hardcoded in services — inject this bean instead.
 * </p>
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.cart")
public class CartProperties {

    /** HttpOnly cookie name that carries the guest cart token. */
    @NotBlank
    private String guestCookieName;

    /** How many days a guest cart cookie / {@code expires_at} remains valid. */
    @NotNull
    @Min(1)
    private Integer guestTtlDays;

    /** Cookie Secure flag. False for local HTTP; true behind HTTPS. */
    @NotNull
    private Boolean guestCookieSecure;
}
