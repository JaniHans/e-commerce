package backend.dto.twofactor;

import jakarta.validation.constraints.NotBlank;

/**
 * Request body for regenerating recovery codes, re-authenticated with a current valid code.
 *
 * @param code the 6-digit code from the authenticator app
 */
public record RecoveryCodesRegenerateRequest(@NotBlank String code) {
}
