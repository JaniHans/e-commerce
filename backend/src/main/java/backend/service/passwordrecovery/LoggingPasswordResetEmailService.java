package backend.service.passwordrecovery;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public class LoggingPasswordResetEmailService implements PasswordResetEmailService {

    @Override
    public void sendPasswordResetLink(String email, String resetLink) {
        log.info("Local password reset link for {}: {}", email, resetLink);
    }
}
