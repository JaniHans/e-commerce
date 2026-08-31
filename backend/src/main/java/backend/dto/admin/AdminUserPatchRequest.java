package backend.dto.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Role assignment. Only {@code ADMIN} and {@code USER} are accepted for registered accounts.
 */
public record AdminUserPatchRequest(
        @NotBlank @Size(max = 16) String role
) {
}
