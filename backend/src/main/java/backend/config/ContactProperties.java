package backend.config;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Destination and envelope for the public contact form.
 * <p>
 * Bound from {@code app.contact.*}. The shop inbox is never a source literal.
 * </p>
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.contact")
public class ContactProperties {

    /** Shop inbox that receives contact-form mail. */
    @NotBlank
    private String to;

    /** Envelope From shown to Mailpit / SMTP. */
    @NotBlank
    private String from;

    /** Subject prefix; the visitor's subject is appended. */
    @NotBlank
    private String subject;
}
