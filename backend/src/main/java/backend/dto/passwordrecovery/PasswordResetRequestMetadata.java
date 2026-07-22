package backend.dto.passwordrecovery;

public record PasswordResetRequestMetadata(String ipAddress, String userAgent) {
}
