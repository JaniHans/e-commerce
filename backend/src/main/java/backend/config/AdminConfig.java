package backend.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Registers admin write-limit properties. Kept separate from {@code SecurityConfig}
 * so product bulk caps do not touch the filter chain.
 */
@Configuration
@EnableConfigurationProperties(AdminProperties.class)
public class AdminConfig {
}
