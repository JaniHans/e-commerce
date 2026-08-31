package backend.dto.admin;

import java.time.Instant;
import java.util.UUID;

/**
 * Admin user list row. Email is the plaintext login identifier, not decrypted profile PII.
 */
public record AdminUserSummaryResponse(
        UUID id,
        String email,
        String username,
        String role,
        Instant createdAt,
        boolean active
) {
}
