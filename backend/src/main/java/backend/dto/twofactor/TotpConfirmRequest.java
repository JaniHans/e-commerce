package backend.dto.twofactor;

import jakarta.validation.constraints.NotBlank;

/**
 * Request body confirming TOTP enrollment with a first valid code.
 *
 * @param code the 6-digit code from the authenticator app
 */
public record TotpConfirmRequest(@NotBlank String code) {
}
