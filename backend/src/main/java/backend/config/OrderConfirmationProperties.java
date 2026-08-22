package backend.config;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * From/subject for post-payment order emails.
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.order-confirmation")
public class OrderConfirmationProperties {

    @NotBlank
    private String emailFrom;

    @NotBlank
    private String emailSubject;

    @NotBlank
    private String paymentFailedEmailSubject;

    @NotBlank
    private String refundEmailSubject;
}
