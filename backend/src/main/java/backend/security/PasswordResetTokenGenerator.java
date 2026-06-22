package backend.security;

import backend.dto.login.user.GeneratedPasswordResetToken;
import org.springframework.stereotype.Component;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

@Component
public class PasswordResetTokenGenerator {

    private static final int TOKEN_BYTES = 32;
    private final SecureRandom secureRandom = new SecureRandom();

    public GeneratedPasswordResetToken generate() {
        byte[] tokenBytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(tokenBytes);
        String transportToken = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        return new GeneratedPasswordResetToken(transportToken, hashToken(tokenBytes));
    }

    public String hashTransportToken(String transportToken) {
        try {
            return hashToken(Base64.getUrlDecoder().decode(transportToken));
        } catch (IllegalArgumentException exception) {
            throw backend.exception.PasswordResetException.invalidOrExpired();
        }
    }

    public String hashMetadata(String metadata) {
        return hashToken(metadata.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private String hashToken(byte[] tokenBytes) {
        try {
            MessageDigest messageDigest = MessageDigest.getInstance("SHA-256");
            return Base64.getUrlEncoder().withoutPadding().encodeToString(messageDigest.digest(tokenBytes));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }
}
