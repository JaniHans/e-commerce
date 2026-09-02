package backend.dto.product;

import java.util.List;

public record ProductSuggestionsResponse(
        List<ProductNameSuggestionResponse> products,
        List<CategoryNameSuggestionResponse> categories
) {
}
