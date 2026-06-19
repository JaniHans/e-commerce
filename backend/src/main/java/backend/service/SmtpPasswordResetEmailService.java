package backend.service;

import backend.config.PasswordRecoveryProperties;
import backend.service.passwordrecovery.PasswordResetEmailService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@Profile("prod")
public class SmtpPasswordResetEmailService implements PasswordResetEmailService {

    private final JavaMailSender mailSender;
    private final PasswordRecoveryProperties passwordRecoveryProperties;
    private final String mailHost;
    private final int mailPort;
    private final String mailUsername;

    public SmtpPasswordResetEmailService(
            JavaMailSender mailSender,
            PasswordRecoveryProperties passwordRecoveryProperties,
            @Value("${spring.mail.host:}") String mailHost,
            @Value("${spring.mail.port:-1}") int mailPort,
            @Value("${spring.mail.username:}") String mailUsername) {
        this.mailSender = mailSender;
        this.passwordRecoveryProperties = passwordRecoveryProperties;
        this.mailHost = mailHost;
        this.mailPort = mailPort;
        this.mailUsername = mailUsername;
    }

    @Override
    public void sendPasswordResetLink(String email, String resetLink) {
        String maskedRecipient = maskEmail(email);
        log.info(
                "Sending password reset email via SMTP host={}:{} auth-user={} from={} subject=\"{}\" to={}",
                mailHost,
                mailPort,
                maskEmail(mailUsername),
                passwordRecoveryProperties.getEmailFrom(),
                passwordRecoveryProperties.getEmailSubject(),
                maskedRecipient);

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

        try {
            mailSender.send(message);
            log.info("Password reset email handed off to SMTP server successfully for to={}", maskedRecipient);
        } catch (MailException exception) {
            log.error("Failed to send password reset email to={} via host={}:{}",
                    maskedRecipient, mailHost, mailPort, exception);
            throw exception;
        }
    }

    private String maskEmail(String email) {
        if (email == null || email.isBlank()) {
            return "<none>";
        }
        int atIndex = email.indexOf('@');
        if (atIndex <= 1) {
            return "***" + (atIndex >= 0 ? email.substring(atIndex) : "");
        }
        return email.charAt(0) + "***" + email.substring(atIndex);
    }
}
