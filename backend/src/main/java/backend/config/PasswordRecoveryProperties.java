package backend.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.password-recovery")
public class PasswordRecoveryProperties {

    @NotNull
    private Duration resetTokenExpiry;

    @NotBlank
    private String frontendResetUrl;

    @NotBlank
    private String emailFrom;

    @NotBlank
    private String emailSubject;
}
