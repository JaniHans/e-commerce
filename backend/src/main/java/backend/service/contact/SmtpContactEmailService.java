package backend.service.contact;

import backend.config.ContactProperties;
import backend.dto.contact.ContactRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Production SMTP delivery for the public contact form. Docker Compose points
 * {@code SPRING_MAIL_HOST} at Mailpit so local prod-profile mail is inspectable.
 */
@Slf4j
@Service
@Profile("prod")
public class SmtpContactEmailService implements ContactEmailService {

    private final JavaMailSender mailSender;
    private final ContactProperties contactProperties;

    public SmtpContactEmailService(JavaMailSender mailSender, ContactProperties contactProperties) {
        this.mailSender = mailSender;
        this.contactProperties = contactProperties;
    }

    @Override
    public void sendContactMessage(ContactRequest request) {
        String maskedSender = maskEmail(request.getEmail());
        log.info(
                "Sending contact email from={} subject=\"{}\" to={} sender={}",
                contactProperties.getFrom(),
                contactProperties.getSubject(),
                maskEmail(contactProperties.getTo()),
                maskedSender);

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(contactProperties.getFrom());
        message.setTo(contactProperties.getTo());
        message.setReplyTo(request.getEmail());
        message.setSubject(contactProperties.getSubject() + ": " + request.getSubject());
        message.setText(plainBody(request));

        try {
            mailSender.send(message);
            log.info("Contact email handed off to SMTP for sender={}", maskedSender);
        } catch (MailException exception) {
            log.error("Failed to send contact email for sender={}", maskedSender, exception);
            throw exception;
        }
    }

    private static String plainBody(ContactRequest request) {
        return """
                Name: %s
                Email: %s
                Subject: %s

                %s
                """.formatted(request.getName(), request.getEmail(), request.getSubject(), request.getMessage());
    }

    private static String maskEmail(String email) {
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
