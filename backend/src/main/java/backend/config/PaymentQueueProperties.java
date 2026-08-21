package backend.config;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Payment status queue topology. Bound from {@code app.payments.queue.*}.
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.payments.queue")
public class PaymentQueueProperties {

    /** When false, publisher is a no-op and no broker connection is required. */
    private boolean enabled;

    @NotBlank
    private String exchange;

    @NotBlank
    private String queueName;

    @NotBlank
    private String dlq;

    @NotBlank
    private String routingKey;

    @NotBlank
    private String orderQueueName;

    @NotBlank
    private String orderDlq;

    @NotBlank
    private String orderRoutingKey;
}
