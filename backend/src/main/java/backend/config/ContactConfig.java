package backend.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Registers contact-form mail properties separately from {@code SecurityConfig}.
 */
@Configuration
@EnableConfigurationProperties(ContactProperties.class)
public class ContactConfig {
}
