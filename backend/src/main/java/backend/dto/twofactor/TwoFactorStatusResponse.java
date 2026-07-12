package backend.dto.twofactor;

/**
 * Reports whether the current user has an enabled second factor.
 *
 * @param enabled {@code true} when an enabled TOTP credential exists
 */
public record TwoFactorStatusResponse(boolean enabled) {
}
