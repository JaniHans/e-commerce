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
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.cart")
public class CartProperties {

    /** HttpOnly cookie name that carries the guest cart token. */
    @NotBlank
    private String guestCookieName = "cart_guest";

    /** How many days a guest cart cookie / {@code expires_at} remains valid. */
    @NotNull
    @Min(1)
    private Integer guestTtlDays = 30;
}
