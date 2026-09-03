package backend.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.context.ConfigurationPropertiesAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class RateLimitPropertiesTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(
                    ConfigurationPropertiesAutoConfiguration.class,
                    RateLimitPropertiesConfiguration.class);

    @Test
    void bindsValidConfiguration() {
        contextRunner
                .withPropertyValues(validPropertyValues())
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    RateLimitProperties properties = context.getBean(RateLimitProperties.class);
                    assertThat(properties.getEnabled()).isTrue();
                    assertThat(properties.getAuth().getCapacity()).isEqualTo(30L);
                    assertThat(properties.getAuth().getRefillTokens()).isEqualTo(30L);
                    assertThat(properties.getAuth().getRefillPeriod()).hasSeconds(60);
                    assertThat(properties.getWrite().getCapacity()).isEqualTo(120L);
                    assertThat(properties.getTrustedProxies()).isEqualTo("frontend");
                });
    }

    @Test
    void rejectsZeroCapacityAtStartup() {
        contextRunner
                .withPropertyValues(validPropertyValues())
                .withPropertyValues("app.rate-limit.auth.capacity=0")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void rejectsMissingRefillPeriodAtStartup() {
        contextRunner
                .withPropertyValues(
                        "app.rate-limit.enabled=true",
                        "app.rate-limit.auth.capacity=10",
                        "app.rate-limit.auth.refill-tokens=10",
                        "app.rate-limit.contact.capacity=10",
                        "app.rate-limit.contact.refill-tokens=10",
                        "app.rate-limit.contact.refill-period=1m",
                        "app.rate-limit.suggestions.capacity=10",
                        "app.rate-limit.suggestions.refill-tokens=10",
                        "app.rate-limit.suggestions.refill-period=1m",
                        "app.rate-limit.catalog.capacity=10",
                        "app.rate-limit.catalog.refill-tokens=10",
                        "app.rate-limit.catalog.refill-period=1m",
                        "app.rate-limit.write.capacity=10",
                        "app.rate-limit.write.refill-tokens=10",
                        "app.rate-limit.write.refill-period=1m")
                .run(context -> assertThat(context).hasFailed());
    }

    private static String[] validPropertyValues() {
        return new String[] {
                "app.rate-limit.enabled=true",
                "app.rate-limit.auth.capacity=30",
                "app.rate-limit.auth.refill-tokens=30",
                "app.rate-limit.auth.refill-period=1m",
                "app.rate-limit.contact.capacity=10",
                "app.rate-limit.contact.refill-tokens=10",
                "app.rate-limit.contact.refill-period=1m",
                "app.rate-limit.suggestions.capacity=120",
                "app.rate-limit.suggestions.refill-tokens=120",
                "app.rate-limit.suggestions.refill-period=1m",
                "app.rate-limit.catalog.capacity=300",
                "app.rate-limit.catalog.refill-tokens=300",
                "app.rate-limit.catalog.refill-period=1m",
                "app.rate-limit.write.capacity=120",
                "app.rate-limit.write.refill-tokens=120",
                "app.rate-limit.write.refill-period=1m",
                "app.rate-limit.trusted-proxies=frontend"
        };
    }

    @Configuration
    @EnableConfigurationProperties(RateLimitProperties.class)
    static class RateLimitPropertiesConfiguration {
    }
}
