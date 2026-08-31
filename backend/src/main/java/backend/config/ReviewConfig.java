package backend.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Registers review paging configuration. Kept separate from {@code SecurityConfig} so the
 * review feature never has a reason to touch the filter chain.
 */
@Configuration
@EnableConfigurationProperties(ReviewProperties.class)
public class ReviewConfig {
}
