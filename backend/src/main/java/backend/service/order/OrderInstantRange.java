package backend.service.order;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/**
 * Parses list {@code from}/{@code to} query values into Instants.
 * <p>
 * Accepts ISO-8601 instants or {@code yyyy-MM-dd} (UTC day bounds).
 * </p>
 */
public final class OrderInstantRange {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ISO_LOCAL_DATE;

    private OrderInstantRange() {
    }

    /**
     * Inclusive range start. Date-only values are midnight UTC of that day.
     *
     * @param raw query string, or {@code null}/blank for no bound
     * @return parsed instant, or {@code null}
     * @throws IllegalArgumentException if the value cannot be parsed
     */
    public static Instant parseFrom(String raw) {
        return parse(raw, true);
    }

    /**
     * Inclusive range end. Date-only values are the last nanosecond of that UTC day.
     *
     * @param raw query string, or {@code null}/blank for no bound
     * @return parsed instant, or {@code null}
     * @throws IllegalArgumentException if the value cannot be parsed
     */
    public static Instant parseTo(String raw) {
        return parse(raw, false);
    }

    private static Instant parse(String raw, boolean startOfDay) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        try {
            if (trimmed.length() == 10) {
                LocalDate date = LocalDate.parse(trimmed, DATE);
                if (startOfDay) {
                    return date.atStartOfDay(ZoneOffset.UTC).toInstant();
                }
                return date.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().minusNanos(1);
            }
            return Instant.parse(trimmed);
        } catch (DateTimeException ex) {
            throw new IllegalArgumentException("Unsupported date value: " + raw);
        }
    }
}
