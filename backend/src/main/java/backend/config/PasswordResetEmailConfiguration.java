package backend.config;

import backend.service.LoggingPasswordResetEmailService;
import backend.service.PasswordResetEmailService;
import backend.service.SmtpPasswordResetEmailService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;

@Configuration
public class PasswordResetEmailConfiguration {

    @Bean
    @ConditionalOnBean(JavaMailSender.class)
    public PasswordResetEmailService smtpPasswordResetEmailService(
            JavaMailSender mailSender,
            PasswordRecoveryProperties passwordRecoveryProperties) {
        return new SmtpPasswordResetEmailService(mailSender, passwordRecoveryProperties);
    }

    @Bean
    @ConditionalOnMissingBean(PasswordResetEmailService.class)
    public PasswordResetEmailService loggingPasswordResetEmailService() {
        return new LoggingPasswordResetEmailService();
    }
}
