package backend.enums;

import java.util.Set;

/**
 * Fulfilment delivery windows an admin must pick before marking an order shipped.
 */
public final class DeliveryWindow {

    public static final String DAYS_1_3 = "1-3 days";
    public static final String DAYS_4_6 = "4-6 days";
    public static final String WEEK_1 = "1 week";

    private static final Set<String> VALUES = Set.of(DAYS_1_3, DAYS_4_6, WEEK_1);

    private DeliveryWindow() {
    }

    /**
     * @param raw value from the admin patch body
     * @return trimmed known window, or {@code null} when blank
     * @throws IllegalArgumentException when the value is present but not allow-listed
     */
    public static String requireKnownOrBlank(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        for (String value : VALUES) {
            if (value.equalsIgnoreCase(trimmed)) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown delivery window");
    }
}
