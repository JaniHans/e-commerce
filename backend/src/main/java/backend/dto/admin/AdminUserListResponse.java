package backend.dto.admin;

import java.util.List;

/**
 * Paged admin user list. Does not include decrypted profile or address fields.
 */
public record AdminUserListResponse(
        List<AdminUserSummaryResponse> items,
        int page,
        int size,
        long totalItems,
        int totalPages
) {
}
