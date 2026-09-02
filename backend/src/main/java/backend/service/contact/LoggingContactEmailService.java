package backend.service.contact;

import backend.dto.contact.ContactRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * Dev/test stand-in: logs that a contact form arrived instead of sending SMTP.
 */
@Slf4j
@Service
@Profile("!prod")
public class LoggingContactEmailService implements ContactEmailService {

    @Override
    public void sendContactMessage(ContactRequest request) {
        log.info(
                "Local contact form sender={} subjectLength={} messageLength={}",
                maskEmail(request.getEmail()),
                request.getSubject() == null ? 0 : request.getSubject().length(),
                request.getMessage() == null ? 0 : request.getMessage().length());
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
