package backend.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Stripe test/live keys, webhook secret, timeouts, and charge currency.
 * Bound from {@code app.stripe.*}.
 * <p>
 * Secret key and webhook secret stay on the server. The publishable key is a
 * frontend env value ({@code VITE_STRIPE_PUBLISHABLE_KEY}), never this property.
 * </p>
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.stripe")
public class StripeProperties {

    /** Stripe secret key ({@code sk_test_...} or {@code sk_live_...}). */
    @NotBlank
    private String secretKey;

    /** ISO 4217 currency code sent to PaymentIntents (lowercase), e.g. {@code eur}. */
    @NotBlank
    @Pattern(regexp = "^[a-z]{3}$", message = "app.stripe.currency must be a 3-letter lowercase ISO 4217 code")
    private String currency;

    /** Stripe webhook signing secret ({@code whsec_...}). */
    @NotBlank
    private String webhookSecret;

    /** TCP connect timeout for Stripe API calls. */
    @NotNull
    private Duration connectTimeout;

    /** HTTP read timeout for Stripe API calls. */
    @NotNull
    private Duration readTimeout;
}
