package backend.service.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.config.AdminProperties;
import backend.dto.product.BulkProductRequest;
import backend.dto.product.ProductCreateRequest;
import backend.dto.product.ProductDetailResponse;
import backend.entity.Product;
import backend.exception.ResourceNotFoundException;
import backend.repository.CategoryRepository;
import backend.repository.ProductRepository;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.stubbing.Answer;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;

@ExtendWith(MockitoExtension.class)
class AdminProductBulkTest {

    @Mock
    private ProductRepository productRepository;
    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private DimensionConverter dimensionConverter;
    @Mock
    private ProductMapper productMapper;
    @Mock
    private ProductImageVariantService productImageVariantService;
    @Mock
    private PlatformTransactionManager transactionManager;

    private ProductCommandService commandService;

    @BeforeEach
    void setUp() {
        AdminProperties adminProperties = new AdminProperties();
        adminProperties.setBulkProductMaxRows(2);
        org.mockito.Mockito.lenient().when(transactionManager.getTransaction(any(TransactionDefinition.class)))
                .thenReturn(new SimpleTransactionStatus());
        commandService = new ProductCommandService(
                productRepository,
                categoryRepository,
                dimensionConverter,
                productMapper,
                adminProperties,
                productImageVariantService,
                transactionManager);
    }

    @Test
    void rowCapIsEnforcedBeforeAnySave() {
        assertThatThrownBy(() -> commandService.bulkCreateProducts(new BulkProductRequest(List.of(
                sample(1L), sample(2L), sample(3L)))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot exceed 2");
        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    void partialSuccessReportsTheFailingIndex() {
        when(productRepository.save(any(Product.class))).thenAnswer(savedProduct(BigInteger.ONE));
        when(productMapper.toDetail(any(Product.class))).thenReturn(detail("1"));
        when(categoryRepository.findByIdAndDeletedAtIsNull(1L)).thenReturn(Optional.empty());

        var first = sample(null);
        var second = sample(1L);
        var response = commandService.bulkCreateProducts(new BulkProductRequest(List.of(first, second)));

        assertThat(response.created()).isEqualTo(1);
        assertThat(response.products()).hasSize(1);
        assertThat(response.failures()).singleElement().satisfies(failure -> {
            assertThat(failure.index()).isEqualTo(1);
            assertThat(failure.message()).contains("Category not found");
        });
        verify(productRepository, times(1)).save(any(Product.class));
    }

    private static ProductCreateRequest sample(Long categoryId) {
        return new ProductCreateRequest(
                "Mug",
                "Ceramic mug",
                new BigDecimal("9.50"),
                10L,
                "House",
                200,
                80,
                80,
                100,
                categoryId,
                "products/mug.jpg");
    }

    private static ProductDetailResponse detail(String id) {
        return new ProductDetailResponse(
                new BigInteger(id),
                "Mug",
                "Ceramic mug",
                new BigDecimal("9.50"),
                10L,
                "House",
                null,
                null,
                BigDecimal.ZERO,
                0,
                null,
                "https://cdn.example/mug.jpg");
    }

    private static Answer<Product> savedProduct(BigInteger id) {
        return invocation -> {
            Product product = invocation.getArgument(0);
            product.setId(id);
            return product;
        };
    }
}
