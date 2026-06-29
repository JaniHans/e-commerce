package backend.dto.twofactor;

import jakarta.validation.constraints.NotBlank;

/**
 * Request body for disabling TOTP, re-authenticated with a current valid code.
 *
 * @param code the 6-digit code from the authenticator app
 */
public record TotpDisableRequest(@NotBlank String code) {
}
