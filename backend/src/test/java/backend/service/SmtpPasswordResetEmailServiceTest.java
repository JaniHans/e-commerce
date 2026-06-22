package backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import backend.config.PasswordRecoveryProperties;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

class SmtpPasswordResetEmailServiceTest {

    @Test
    void sendPasswordResetLinkBuildsExpectedEmailMessage() {
        JavaMailSender mailSender = org.mockito.Mockito.mock(JavaMailSender.class);
        PasswordRecoveryProperties properties = new PasswordRecoveryProperties();
        properties.setResetTokenExpiry(java.time.Duration.ofMinutes(30));
        properties.setFrontendResetUrl("http://localhost:5173/reset-password");
        properties.setEmailFrom("no-reply@example.test");
        properties.setEmailSubject("Reset your password");
        SmtpPasswordResetEmailService emailService = new SmtpPasswordResetEmailService(
                mailSender, properties, "smtp.gmail.com", 587, "sender@example.test");

        emailService.sendPasswordResetLink(
                "shopper@example.test",
                "http://localhost:5173/reset-password?token=transport-token"
        );

        ArgumentCaptor<SimpleMailMessage> messageCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(messageCaptor.capture());
        SimpleMailMessage message = messageCaptor.getValue();

        assertThat(message.getFrom()).isEqualTo("no-reply@example.test");
        assertThat(message.getTo()).containsExactly("shopper@example.test");
        assertThat(message.getSubject()).isEqualTo("Reset your password");
        assertThat(message.getText()).contains("http://localhost:5173/reset-password?token=transport-token");
    }
}
