package backend.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Type-safe configuration for the optional user-enabled two-factor authentication.
 * <p>
 * {@code encryptionKey} is a Base64-encoded 256-bit key used to protect stored TOTP
 * secrets with AES-GCM. The challenge lifetime and failure ceiling bound the
 * single-use pending login correlator.
 * </p>
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.two-factor")
public class TwoFactorProperties {

    /** Issuer label shown in the authenticator app and embedded in the otpauth URI. */
    @NotBlank
    private String issuer;

    /** Base64-encoded 256-bit AES key used to encrypt stored TOTP secrets. */
    @NotBlank
    private String encryptionKey;

    /** Lifetime of a pending login challenge before it expires. */
    @NotNull
    private Duration challengeTtl;

    /** Maximum number of failed verify attempts before a challenge is rejected. */
    @Min(1)
    private int maxFailures;

    /** Number of recovery codes generated when 2FA is enabled or codes are regenerated. */
    @Min(1)
    private int recoveryCodeCount;

    /** RFC 6238 time-step size in seconds used to derive the TOTP counter. */
    @Min(1)
    private int timeStepSeconds;

    /** Number of digits in a generated/verified TOTP code. */
    @Min(6)
    private int codeDigits;

    /** Number of adjacent time steps (before and after the current one) accepted for clock drift. */
    @Min(0)
    private int verificationWindow;

    /** Maximum {@code /api/auth/2fa/verify} attempts allowed per client IP within {@link #verifyRateLimitWindow}. */
    @Min(1)
    private int verifyRateLimitMaxAttempts;

    /** Sliding time window over which {@link #verifyRateLimitMaxAttempts} is enforced per client IP. */
    @NotNull
    private Duration verifyRateLimitWindow;
}
