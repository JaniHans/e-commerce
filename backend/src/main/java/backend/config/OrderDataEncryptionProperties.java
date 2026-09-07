package backend.config;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * AES-256-GCM key for user and order PII plus payment provider references.
 * <p>
 * Bound from {@code app.order-data.*}. The value must be a Base64-encoded 256-bit key,
 * independent from {@code app.two-factor.encryption-key}.
 * </p>
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.order-data")
public class OrderDataEncryptionProperties {

    /** Base64-encoded 256-bit AES key used to protect sensitive database columns. */
    @NotBlank
    private String encryptionKey;
}
