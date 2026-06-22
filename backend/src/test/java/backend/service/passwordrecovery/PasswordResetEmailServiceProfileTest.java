package backend.service.passwordrecovery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import backend.config.PasswordRecoveryProperties;
import backend.service.SmtpPasswordResetEmailService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;

class PasswordResetEmailServiceProfileTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(
                    LoggingPasswordResetEmailService.class,
                    SmtpPasswordResetEmailService.class,
                    PasswordResetEmailServiceTestConfig.class
            )
            .withPropertyValues(
                    "spring.mail.host=smtp.example.test",
                    "spring.mail.port=587",
                    "spring.mail.username=smtp-user@example.test"
            );

    @Test
    void defaultProfileUsesLoggingPasswordResetEmailService() {
        contextRunner.run(context -> assertThat(context)
                .hasSingleBean(PasswordResetEmailService.class)
                .hasSingleBean(LoggingPasswordResetEmailService.class)
                .doesNotHaveBean(SmtpPasswordResetEmailService.class));
    }

    @Test
    void prodProfileUsesSmtpPasswordResetEmailService() {
        contextRunner
                .withPropertyValues("spring.profiles.active=prod")
                .run(context -> assertThat(context)
                        .hasSingleBean(PasswordResetEmailService.class)
                        .hasSingleBean(SmtpPasswordResetEmailService.class)
                        .doesNotHaveBean(LoggingPasswordResetEmailService.class));
    }

    @Configuration(proxyBeanMethods = false)
    static class PasswordResetEmailServiceTestConfig {

        @Bean
        PasswordRecoveryProperties passwordRecoveryProperties() {
            PasswordRecoveryProperties properties = new PasswordRecoveryProperties();
            properties.setEmailFrom("no-reply@example.test");
            properties.setEmailSubject("Reset your password");
            return properties;
        }

        @Bean
        JavaMailSender mailSender() {
            return mock(JavaMailSender.class);
        }
    }
}
