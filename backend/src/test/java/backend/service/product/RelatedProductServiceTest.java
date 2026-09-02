package backend.service.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.config.ProductProperties;
import backend.dto.product.ProductSummaryResponse;
import backend.entity.Category;
import backend.entity.Product;
import backend.exception.ResourceNotFoundException;
import backend.repository.ProductRepository;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class RelatedProductServiceTest {

    private static final BigInteger PRODUCT_ID = BigInteger.valueOf(10);
    private static final Long CATEGORY_ID = 7L;

    @Mock
    private ProductRepository productRepository;
    @Mock
    private ProductMapper productMapper;

    private RelatedProductService relatedProductService;

    @BeforeEach
    void setUp() {
        ProductProperties properties = new ProductProperties();
        properties.setFeaturedSize(5);
        properties.setRelatedSize(3);
        properties.setDescriptionExcerptLength(160);
        properties.setSuggestionSize(8);
        relatedProductService = new RelatedProductService(productRepository, productMapper, properties);
    }

    @Test
    void unknownProductIsNotFound() {
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> relatedProductService.listRelated(PRODUCT_ID))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Product not found");
    }

    @Test
    void softDeletedProductIsNotFound() {
        Product deleted = sourceProduct();
        deleted.setDeletedAt(Instant.parse("2026-09-01T10:00:00Z"));
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(deleted));

        assertThatThrownBy(() -> relatedProductService.listRelated(PRODUCT_ID))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void productWithoutCategoryReturnsEmptyWithoutQuerying() {
        Product product = sourceProduct();
        product.setCategory(null);
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));

        assertThat(relatedProductService.listRelated(PRODUCT_ID)).isEmpty();
        verify(productRepository, never()).findRecommended(any(), any(), any());
    }

    @Test
    void excludesTheProductItselfAndUsesConfiguredSize() {
        Product source = sourceProduct();
        Product related = product(11L);
        ProductSummaryResponse relatedSummary = summary(11L);
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(source));
        when(productRepository.findRecommended(eq(List.of(CATEGORY_ID)), eq(List.of(PRODUCT_ID)), any(Pageable.class)))
                .thenReturn(List.of(related));
        when(productMapper.toSummary(related)).thenReturn(relatedSummary);

        List<ProductSummaryResponse> result = relatedProductService.listRelated(PRODUCT_ID);

        assertThat(result).containsExactly(relatedSummary);
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(productRepository).findRecommended(
                eq(List.of(CATEGORY_ID)),
                eq(List.of(PRODUCT_ID)),
                pageable.capture());
        assertThat(pageable.getValue().getPageSize()).isEqualTo(3);
        assertThat(result.stream().map(ProductSummaryResponse::id)).doesNotContain(PRODUCT_ID);
    }

    @Test
    void preservesRepositoryOrder() {
        Product source = sourceProduct();
        Product first = product(20L);
        Product second = product(21L);
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(source));
        when(productRepository.findRecommended(eq(List.of(CATEGORY_ID)), eq(List.of(PRODUCT_ID)), any(Pageable.class)))
                .thenReturn(List.of(first, second));
        when(productMapper.toSummary(first)).thenReturn(summary(20L));
        when(productMapper.toSummary(second)).thenReturn(summary(21L));

        assertThat(relatedProductService.listRelated(PRODUCT_ID))
                .extracting(ProductSummaryResponse::id)
                .containsExactly(BigInteger.valueOf(20), BigInteger.valueOf(21));
    }

    private static Product sourceProduct() {
        Product product = product(PRODUCT_ID.longValue());
        Category category = new Category();
        category.setId(CATEGORY_ID);
        product.setCategory(category);
        return product;
    }

    private static Product product(long id) {
        Product product = new Product();
        product.setId(BigInteger.valueOf(id));
        product.setStockQuantity(4);
        return product;
    }

    private static ProductSummaryResponse summary(long id) {
        return new ProductSummaryResponse(
                BigInteger.valueOf(id),
                "Related " + id,
                BigDecimal.TEN,
                "Profumo",
                CATEGORY_ID,
                "Candles",
                BigDecimal.ONE,
                1,
                null,
                true,
                "Beeswax");
    }
}
