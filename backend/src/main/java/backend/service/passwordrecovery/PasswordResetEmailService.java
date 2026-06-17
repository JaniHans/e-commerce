package backend.service.passwordrecovery;

public interface PasswordResetEmailService {

    void sendPasswordResetLink(String email, String resetLink);
}
