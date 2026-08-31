package backend.enums;

import org.springframework.data.domain.Sort;

import java.util.Locale;

/**
 * Allow-listed sort keys for {@code GET /api/products/{productId}/reviews}.
 * <p>
 * Every option ends on {@code id} so two reviews sharing a sort key keep a stable
 * order across pages.
 * </p>
 */
public enum ReviewSort {

    HELPFUL(Sort.by(Sort.Order.desc("helpfulCount"), Sort.Order.desc("id"))),
    NEWEST(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))),
    RATING(Sort.by(Sort.Order.desc("rating"), Sort.Order.desc("id")));

    private final Sort sort;

    ReviewSort(Sort sort) {
        this.sort = sort;
    }

    public Sort toSort() {
        return sort;
    }

    /**
     * Parses the OpenAPI {@code sort} query value.
     *
     * @param raw query string, or {@code null}/blank for {@link #HELPFUL}
     * @return matching sort
     * @throws IllegalArgumentException if the value is not in the allow-list
     */
    public static ReviewSort fromQuery(String raw) {
        if (raw == null || raw.isBlank()) {
            return HELPFUL;
        }
        return switch (raw.toLowerCase(Locale.ROOT)) {
            case "helpful" -> HELPFUL;
            case "newest" -> NEWEST;
            case "rating" -> RATING;
            default -> throw new IllegalArgumentException("Unsupported sort value: " + raw);
        };
    }
}
