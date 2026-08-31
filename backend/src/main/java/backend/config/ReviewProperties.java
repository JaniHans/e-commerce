package backend.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Paging limits for the product review read API.
 * <p>
 * Bound from {@code app.review.*}. The comment length cap is not here: it mirrors the
 * {@code review.comment VARCHAR(255)} column and is enforced by the DTO annotation.
 * </p>
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.review")
public class ReviewProperties {

    /** Page size used when the client sends no {@code size} parameter. */
    @NotNull
    @Min(1)
    private Integer defaultPageSize;

    /** Hard ceiling on {@code size}, so one request cannot pull an entire review history. */
    @NotNull
    @Min(1)
    private Integer maxPageSize;

    /** Ceiling on how many product ids a single eligibility lookup may ask about. */
    @NotNull
    @Min(1)
    private Integer maxEligibilityBatchSize;

    /**
     * Clamps a client-supplied page size into the configured range.
     *
     * @param requestedSize size from the query string, or {@code null} when absent
     * @return a size between 1 and {@link #getMaxPageSize()}
     */
    public int resolvePageSize(Integer requestedSize) {
        int size = requestedSize == null ? defaultPageSize : requestedSize;
        return Math.min(Math.max(size, 1), maxPageSize);
    }

    @AssertTrue(message = "app.review.default-page-size must not exceed app.review.max-page-size")
    public boolean isDefaultPageSizeWithinMax() {
        return defaultPageSize == null || maxPageSize == null || defaultPageSize <= maxPageSize;
    }
}
