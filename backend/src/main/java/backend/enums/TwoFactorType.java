package backend.enums;

/**
 * Supported second-factor authenticator types.
 * <p>
 * TOTP (RFC 6238) is the first implemented factor. Additional stronger
 * authenticators (for example WebAuthn/passkeys) may be added later without
 * changing the persistence shape of {@code two_factor_credential}.
 * </p>
 */
public enum TwoFactorType {

    /** Time-based one-time password authenticator (RFC 6238). */
    TOTP
}
