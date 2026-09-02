package backend.service;

import backend.entity.Profile;
import backend.entity.User;

/**
 * Resolves the storefront greeting label from a profile first name.
 * <p>
 * Email addresses are never used as a display name, including Gmail logins.
 * </p>
 */
public final class GreetingName {

    private GreetingName() {
    }

    /**
     * @param user authenticated account, possibly without a profile row
     * @return trimmed first name, or {@code null} when missing or an email
     */
    public static String firstNameOf(User user) {
        if (user == null) {
            return null;
        }
        return sanitized(user.getProfile());
    }

    private static String sanitized(Profile profile) {
        if (profile == null) {
            return null;
        }
        return sanitized(profile.getFirstName());
    }

    /**
     * @param value candidate first name
     * @return trimmed name, or {@code null} when blank or contains {@code @}
     */
    public static String sanitized(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty() || trimmed.indexOf('@') >= 0) {
            return null;
        }
        return trimmed;
    }
}
