package backend.enums;

import java.util.Locale;
import java.util.Set;

/**
 * Allow-listed {@code customer_order.status} values for list filtering.
 */
public final class OrderStatusFilter {

    public static final Set<String> VALUES = Set.of(
            "pending", "paid", "shipped", "delivered", "cancelled");

    private OrderStatusFilter() {
    }

    /**
     * @param raw query string, or {@code null}/blank for no filter
     * @return lowercase status, or {@code null} when omitted
     * @throws IllegalArgumentException if the value is not in the allow-list
     */
    public static String fromQuery(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.toLowerCase(Locale.ROOT);
        if (!VALUES.contains(normalized)) {
            throw new IllegalArgumentException("Unsupported status value: " + raw);
        }
        return normalized;
    }
}
