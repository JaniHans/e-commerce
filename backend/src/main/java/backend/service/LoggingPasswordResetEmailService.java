package backend.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class LoggingPasswordResetEmailService implements PasswordResetEmailService {

    @Override
    public void sendPasswordResetLink(String email, String resetLink) {
        log.info("Local password reset link for {}: {}", email, resetLink);
    }
}
