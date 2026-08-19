package backend.enums;

import java.util.Locale;

/**
 * Allow-listed sort keys for {@code GET /api/orders}.
 */
public enum OrderSort {
    DATE_DESC,
    DATE_ASC,
    STATUS_ASC,
    STATUS_DESC;

    /**
     * Parses the OpenAPI {@code sort} query value.
     *
     * @param raw query string, or {@code null}/blank for {@link #DATE_DESC}
     * @return matching sort
     * @throws IllegalArgumentException if the value is not in the allow-list
     */
    public static OrderSort fromQuery(String raw) {
        if (raw == null || raw.isBlank()) {
            return DATE_DESC;
        }
        return switch (raw.toLowerCase(Locale.ROOT)) {
            case "date_desc" -> DATE_DESC;
            case "date_asc" -> DATE_ASC;
            case "status_asc" -> STATUS_ASC;
            case "status_desc" -> STATUS_DESC;
            default -> throw new IllegalArgumentException("Unsupported sort value: " + raw);
        };
    }
}
