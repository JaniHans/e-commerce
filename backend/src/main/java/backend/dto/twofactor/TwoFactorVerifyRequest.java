package backend.dto.twofactor;

import jakarta.validation.constraints.NotBlank;

/**
 * Second-step verification request submitting the server-minted challenge and a code.
 *
 * @param challengeId the correlator returned by the login step
 * @param code a TOTP code or a recovery code
 */
public record TwoFactorVerifyRequest(@NotBlank String challengeId, @NotBlank String code) {
}
