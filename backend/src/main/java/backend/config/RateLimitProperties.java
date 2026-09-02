package backend.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Token-bucket capacities and refill rates for the platform rate limiter.
 * <p>
 * Bound from {@code app.rate-limit.*}. Filter code never hard-codes bucket sizes.
 * State is in-memory per process; a shared store is required behind more than one instance.
 * </p>
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.rate-limit")
public class RateLimitProperties {

    /** When false, the filter is a no-op. */
    @NotNull
    private Boolean enabled;

    @Valid
    @NotNull
    @NestedConfigurationProperty
    private BucketSpec auth = new BucketSpec();

    @Valid
    @NotNull
    @NestedConfigurationProperty
    private BucketSpec contact = new BucketSpec();

    @Valid
    @NotNull
    @NestedConfigurationProperty
    private BucketSpec suggestions = new BucketSpec();

    @Valid
    @NotNull
    @NestedConfigurationProperty
    private BucketSpec catalog = new BucketSpec();

    @Valid
    @NotNull
    @NestedConfigurationProperty
    private BucketSpec write = new BucketSpec();

    /**
     * One token bucket: capacity plus greedy refill.
     */
    @Getter
    @Setter
    public static class BucketSpec {

        @NotNull
        @Min(1)
        private Long capacity;

        @NotNull
        @Min(1)
        private Long refillTokens;

        @NotNull
        private Duration refillPeriod;
    }
}
