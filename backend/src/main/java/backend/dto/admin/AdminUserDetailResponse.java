package backend.dto.admin;

import java.time.Instant;
import java.util.UUID;

/**
 * Admin user detail for support. Profile/address PII is omitted; email is the login identifier.
 */
public record AdminUserDetailResponse(
        UUID id,
        String email,
        String username,
        String role,
        Instant createdAt,
        Instant deletedAt,
        boolean active,
        boolean twoFactorEnabled
) {
}
