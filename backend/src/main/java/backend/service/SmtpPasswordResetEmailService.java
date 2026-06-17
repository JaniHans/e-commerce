package backend.service;

import backend.config.PasswordRecoveryProperties;
import backend.service.passwordrecovery.PasswordResetEmailService;
import org.springframework.context.annotation.Profile;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@Profile("prod")
public class SmtpPasswordResetEmailService implements PasswordResetEmailService {

    private final JavaMailSender mailSender;
    private final PasswordRecoveryProperties passwordRecoveryProperties;

    public SmtpPasswordResetEmailService(
            JavaMailSender mailSender,
            PasswordRecoveryProperties passwordRecoveryProperties) {
        this.mailSender = mailSender;
        this.passwordRecoveryProperties = passwordRecoveryProperties;
    }

    @Override
    public void sendPasswordResetLink(String email, String resetLink) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(passwordRecoveryProperties.getEmailFrom());
        message.setTo(email);
        message.setSubject(passwordRecoveryProperties.getEmailSubject());
        message.setText("""
                A password reset was requested for your account.

                Use this link to choose a new password:
                %s

                If you did not request this, ignore this email.
                """.formatted(resetLink));

        mailSender.send(message);
    }
}
