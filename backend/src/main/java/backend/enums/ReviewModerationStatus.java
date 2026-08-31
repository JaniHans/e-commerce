package backend.enums;

import java.util.Locale;

/**
 * Moderation lifecycle of a product review.
 * <p>
 * Stored lowercase in {@code review.moderation_status}. Public catalog reads and rating
 * aggregates include {@link #APPROVED} only.
 * </p>
 */
public enum ReviewModerationStatus {
    PENDING,
    APPROVED,
    REJECTED;

    /**
     * @param raw query or JSON value, any case
     * @return matching status
     * @throws IllegalArgumentException when the value is unknown
     */
    public static ReviewModerationStatus fromQuery(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Unknown moderation status");
        }
        try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Unknown moderation status");
        }
    }

    /**
     * @return wire/database value
     */
    public String toWire() {
        return name().toLowerCase(Locale.ROOT);
    }
}
