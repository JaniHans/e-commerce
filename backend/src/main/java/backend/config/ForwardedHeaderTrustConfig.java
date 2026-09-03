package backend.config;

import backend.security.StripUntrustedForwardedHeadersValve;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Tomcat valve that ignores forwarded headers from anyone except configured proxies.
 */
@Configuration
@EnableConfigurationProperties(RateLimitProperties.class)
public class ForwardedHeaderTrustConfig {

    @Bean
    WebServerFactoryCustomizer<TomcatServletWebServerFactory> stripUntrustedForwardedHeaders(
            RateLimitProperties rateLimitProperties) {
        return factory -> factory.addEngineValves(new StripUntrustedForwardedHeadersValve(rateLimitProperties));
    }
}
