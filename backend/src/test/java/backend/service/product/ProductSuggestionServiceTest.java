package backend.service.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.config.ProductProperties;
import backend.dto.product.ProductSuggestionsResponse;
import backend.entity.Category;
import backend.entity.Product;
import backend.repository.CategoryRepository;
import backend.repository.ProductRepository;
import java.math.BigInteger;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class ProductSuggestionServiceTest {

    @Mock
    private ProductRepository productRepository;
    @Mock
    private CategoryRepository categoryRepository;

    private ProductSuggestionService productSuggestionService;

    @BeforeEach
    void setUp() {
        ProductProperties properties = new ProductProperties();
        properties.setFeaturedSize(5);
        properties.setRelatedSize(4);
        properties.setDescriptionExcerptLength(160);
        properties.setSuggestionSize(2);
        productSuggestionService = new ProductSuggestionService(
                productRepository, categoryRepository, properties);
    }

    @Test
    void emptyQueryReturnsEmptyWithoutHittingRepositories() {
        ProductSuggestionsResponse result = productSuggestionService.suggest("   ");

        assertThat(result.products()).isEmpty();
        assertThat(result.categories()).isEmpty();
        verify(productRepository, never()).findByDeletedAtIsNullAndNameContainingIgnoreCase(any(), any());
        verify(categoryRepository, never()).findByDeletedAtIsNullAndNameContainingIgnoreCase(any(), any());
    }

    @Test
    void matchesAreCaseInsensitiveAndCapped() {
        Product product = new Product();
        product.setId(BigInteger.ONE);
        product.setName("Beeswax Pillar");
        Category category = new Category();
        category.setId(3L);
        category.setName("Pillars");
        when(productRepository.findByDeletedAtIsNullAndNameContainingIgnoreCase(eq("PILLAR"), any(Pageable.class)))
                .thenReturn(List.of(product));
        when(categoryRepository.findByDeletedAtIsNullAndNameContainingIgnoreCase(eq("PILLAR"), any(Pageable.class)))
                .thenReturn(List.of(category));

        ProductSuggestionsResponse result = productSuggestionService.suggest("PILLAR");

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(productRepository).findByDeletedAtIsNullAndNameContainingIgnoreCase(eq("PILLAR"), pageable.capture());
        assertThat(pageable.getValue().getPageSize()).isEqualTo(2);
        verify(categoryRepository).findByDeletedAtIsNullAndNameContainingIgnoreCase(eq("PILLAR"), any(Pageable.class));
        assertThat(result.products()).hasSize(1);
        assertThat(result.products().get(0).name()).isEqualTo("Beeswax Pillar");
        assertThat(result.categories()).hasSize(1);
        assertThat(result.categories().get(0).name()).isEqualTo("Pillars");
    }

    @Test
    void nullQueryReturnsEmpty() {
        ProductSuggestionsResponse result = productSuggestionService.suggest(null);

        assertThat(result.products()).isEmpty();
        assertThat(result.categories()).isEmpty();
    }
}
