package backend.service.orderemail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import backend.config.OrderConfirmationProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;

class OrderConfirmationEmailServiceProfileTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(
                    LoggingOrderConfirmationEmailService.class,
                    SmtpOrderConfirmationEmailService.class,
                    OrderConfirmationEmailServiceTestConfig.class
            );

    @Test
    void defaultProfileUsesLoggingOrderConfirmationEmailService() {
        contextRunner.run(context -> assertThat(context)
                .hasSingleBean(OrderConfirmationEmailService.class)
                .hasSingleBean(LoggingOrderConfirmationEmailService.class)
                .doesNotHaveBean(SmtpOrderConfirmationEmailService.class));
    }

    @Test
    void prodProfileUsesSmtpOrderConfirmationEmailService() {
        contextRunner
                .withPropertyValues("spring.profiles.active=prod")
                .run(context -> assertThat(context)
                        .hasSingleBean(OrderConfirmationEmailService.class)
                        .hasSingleBean(SmtpOrderConfirmationEmailService.class)
                        .doesNotHaveBean(LoggingOrderConfirmationEmailService.class));
    }

    @Configuration(proxyBeanMethods = false)
    static class OrderConfirmationEmailServiceTestConfig {

        @Bean
        OrderConfirmationProperties orderConfirmationProperties() {
            OrderConfirmationProperties properties = new OrderConfirmationProperties();
            properties.setEmailFrom("no-reply@example.test");
            properties.setEmailSubject("Your order confirmation");
            properties.setPaymentFailedEmailSubject("Your payment could not be completed");
            properties.setRefundEmailSubject("Your refund has been processed");
            return properties;
        }

        @Bean
        JavaMailSender mailSender() {
            return mock(JavaMailSender.class);
        }
    }
}
