package backend.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Caps for storefront product reads: featured grid, related strip, list excerpts, and typeahead.

 * <p>
 * Bound from {@code app.product.*}. No literals in the query services.
 * </p>
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.product")
public class ProductProperties {

    /** How many in-stock products {@code GET /api/products/featured} returns. */
    @NotNull
    @Min(1)
    private Integer featuredSize;

    /** How many same-category products {@code GET /api/products/{id}/related} returns. */
    @NotNull
    @Min(1)
    private Integer relatedSize;

    /** Maximum character length of {@code descriptionExcerpt} on product summaries. */
    @NotNull
    @Min(1)
    private Integer descriptionExcerptLength;

    /** How many product and category name hits {@code GET /api/products/suggestions} returns each. */
    @NotNull
    @Min(1)
    private Integer suggestionSize;
}
