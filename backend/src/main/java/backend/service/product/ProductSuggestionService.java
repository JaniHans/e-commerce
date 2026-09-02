package backend.service.product;

import backend.config.ProductProperties;
import backend.dto.product.CategoryNameSuggestionResponse;
import backend.dto.product.ProductNameSuggestionResponse;
import backend.dto.product.ProductSuggestionsResponse;
import backend.repository.CategoryRepository;
import backend.repository.ProductRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * Typeahead matches on product name and category name. Empty {@code q} is an empty result.
 */
@Service
public class ProductSuggestionService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final ProductProperties productProperties;

    public ProductSuggestionService(
            ProductRepository productRepository,
            CategoryRepository categoryRepository,
            ProductProperties productProperties) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.productProperties = productProperties;
    }

    /**
     * Case-insensitive name matches, capped by {@code app.product.suggestion-size}.
     *
     * @param query typeahead text; blank returns empty lists without hitting the database
     * @return product and category name hits, each list at most the configured size
     */
    @Transactional(readOnly = true)
    public ProductSuggestionsResponse suggest(String query) {
        if (!StringUtils.hasText(query)) {
            return new ProductSuggestionsResponse(List.of(), List.of());
        }
        String trimmed = query.trim();
        int size = productProperties.getSuggestionSize();
        PageRequest page = PageRequest.of(0, size);
        List<ProductNameSuggestionResponse> products = productRepository
                .findByDeletedAtIsNullAndNameContainingIgnoreCase(trimmed, page)
                .stream()
                .map(product -> new ProductNameSuggestionResponse(product.getId(), product.getName()))
                .toList();
        List<CategoryNameSuggestionResponse> categories = categoryRepository
                .findByDeletedAtIsNullAndNameContainingIgnoreCase(trimmed, page)
                .stream()
                .map(category -> new CategoryNameSuggestionResponse(category.getId(), category.getName()))
                .toList();
        return new ProductSuggestionsResponse(products, categories);
    }
}
