package backend.service.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.config.ProductProperties;
import backend.dto.product.ProductSummaryResponse;
import backend.entity.Product;
import backend.repository.ProductRepository;
import backend.service.checkout.CheckoutOrderFactory;
import java.math.BigDecimal;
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
class FeaturedProductServiceTest {

    @Mock
    private ProductRepository productRepository;
    @Mock
    private ProductMapper productMapper;

    private FeaturedProductService featuredProductService;

    @BeforeEach
    void setUp() {
        ProductProperties properties = new ProductProperties();
        properties.setFeaturedSize(2);
        properties.setRelatedSize(4);
        properties.setDescriptionExcerptLength(160);
        properties.setSuggestionSize(8);
        featuredProductService = new FeaturedProductService(productRepository, productMapper, properties);
    }

    @Test
    void requestsConfiguredSizeAndPaidSalesStatuses() {
        when(productRepository.findFeaturedIds(eq(FeaturedProductService.PAID_STATUSES), any(Pageable.class)))
                .thenReturn(List.of());

        featuredProductService.listFeatured();

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(productRepository).findFeaturedIds(eq(FeaturedProductService.PAID_STATUSES), pageable.capture());
        assertThat(pageable.getValue().getPageSize()).isEqualTo(2);
        assertThat(FeaturedProductService.PAID_STATUSES).containsExactly(
                CheckoutOrderFactory.ORDER_PAID,
                CheckoutOrderFactory.ORDER_SHIPPED,
                CheckoutOrderFactory.ORDER_DELIVERED);
    }

    @Test
    void mapsRepositoryOrderWithoutReordering() {
        Product first = product(1L);
        Product second = product(2L);
        ProductSummaryResponse firstSummary = summary(1L);
        ProductSummaryResponse secondSummary = summary(2L);
        when(productRepository.findFeaturedIds(eq(FeaturedProductService.PAID_STATUSES), any(Pageable.class)))
                .thenReturn(List.of(BigInteger.ONE, BigInteger.TWO));
        when(productRepository.findWithCategoryByIdIn(List.of(BigInteger.ONE, BigInteger.TWO)))
                .thenReturn(List.of(second, first));
        when(productMapper.toSummary(first)).thenReturn(firstSummary);
        when(productMapper.toSummary(second)).thenReturn(secondSummary);

        List<ProductSummaryResponse> result = featuredProductService.listFeatured();

        assertThat(result).containsExactly(firstSummary, secondSummary);
    }

    @Test
    void coercesJdbcLongIdsToProductIds() {
        Product first = product(1L);
        ProductSummaryResponse firstSummary = summary(1L);
        when(productRepository.findFeaturedIds(eq(FeaturedProductService.PAID_STATUSES), any(Pageable.class)))
                .thenReturn(List.of(1L));
        when(productRepository.findWithCategoryByIdIn(List.of(BigInteger.ONE)))
                .thenReturn(List.of(first));
        when(productMapper.toSummary(first)).thenReturn(firstSummary);

        List<ProductSummaryResponse> result = featuredProductService.listFeatured();

        assertThat(result).containsExactly(firstSummary);
    }

    private static Product product(long id) {
        Product product = new Product();
        product.setId(BigInteger.valueOf(id));
        product.setStockQuantity(3);
        return product;
    }

    private static ProductSummaryResponse summary(long id) {
        return new ProductSummaryResponse(
                BigInteger.valueOf(id),
                "Candle " + id,
                BigDecimal.TEN,
                "Profumo",
                1L,
                "Candles",
                BigDecimal.ONE,
                1,
                null,
                true,
                "Warm wax");
    }
}
