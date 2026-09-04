package backend.loadtest;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Tunable seed counts for load-test data generation.
 * Bound from {@code loadtest.*} in {@code application-loadtest-seed.properties}.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "loadtest")
public class LoadTestSeederProperties {

    private int products = 200;
    private int users = 100;
    private long stockPerProduct = 10_000;
}
