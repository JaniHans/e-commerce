package backend.dto.twofactor;

/**
 * Enrollment payload returned when a user starts TOTP setup.
 *
 * @param secret the Base32 shared secret for manual entry
 * @param otpauthUri the otpauth provisioning URI for QR rendering
 * @param issuer the issuer label shown in the authenticator app
 */
public record TotpSetupResponse(String secret, String otpauthUri, String issuer) {
}
