package backend.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Registers storefront product read caps. Kept separate from {@code SecurityConfig}
 * so catalog reads never have a reason to touch the filter chain.
 */
@Configuration
@EnableConfigurationProperties(ProductProperties.class)
public class ProductConfig {
}
