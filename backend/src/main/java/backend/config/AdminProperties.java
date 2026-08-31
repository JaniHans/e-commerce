package backend.config;

import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Admin-console write limits.
 * <p>
 * Bound from {@code app.admin.*}. Bulk upload is an amplification vector, so the row
 * cap is required configuration rather than a hardcoded constant.
 * </p>
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.admin")
public class AdminProperties {

    /** Maximum products accepted in one {@code POST /api/admin/products/bulk} request. */
    @Min(1)
    private int bulkProductMaxRows = 100;
}
