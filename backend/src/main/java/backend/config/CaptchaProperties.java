package backend.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.captcha")
public class CaptchaProperties {

    private boolean enabled;

    @NotBlank
    private String provider = "google-recaptcha-v3";

    private String secret = "";

    @DecimalMin("0.0")
    @DecimalMax("1.0")
    private double minimumScore = 0.5;

    private LoginRequiredMode loginRequiredMode = LoginRequiredMode.OFF;

    @AssertTrue(message = "app.captcha.secret must be configured when CAPTCHA is enabled")
    public boolean isSecretConfiguredWhenEnabled() {
        return !enabled || (secret != null && !secret.isBlank());
    }

    public enum LoginRequiredMode {
        OFF,
        ADAPTIVE
    }
}
