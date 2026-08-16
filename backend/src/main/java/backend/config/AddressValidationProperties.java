package backend.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Google Address Validation client settings.
 * <p>
 * When {@code enabled} is false, checkout uses syntactic checks only (CI and
 * local machines without billing). The API key is never logged.
 * </p>
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.address-validation")
public class AddressValidationProperties {

    /** When false, {@code LoggingAddressValidationService} is used instead of Google. */
    private boolean enabled;

    /** Maps API key restricted to Address Validation. Unused when disabled. */
    private String apiKey;

    /** Full validateAddress URL; tests may override to a WireMock base. */
    @NotBlank
    private String baseUrl;

    /** TCP connect timeout for Google. */
    @NotNull
    private Duration connectTimeout;

    /** HTTP read timeout for Google. */
    @NotNull
    private Duration readTimeout;

    @AssertTrue(message = "app.address-validation.api-key must be set when address validation is enabled")
    public boolean isApiKeyConfiguredWhenEnabled() {
        return !enabled || (apiKey != null && !apiKey.isBlank());
    }
}
