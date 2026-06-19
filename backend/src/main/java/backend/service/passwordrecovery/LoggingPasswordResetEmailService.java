package backend.service.passwordrecovery;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@Profile("localdev")
public class LoggingPasswordResetEmailService implements PasswordResetEmailService {

    @Override
    public void sendPasswordResetLink(String email, String resetLink) {
        log.info("Local password reset link for {}: {}", email, resetLink);
    }
}
