package backend.service;

public interface PasswordResetEmailService {

    void sendPasswordResetLink(String email, String resetLink);
}
