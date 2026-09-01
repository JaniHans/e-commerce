package backend.service.product;

import backend.config.ProductProperties;
import backend.dto.product.ProductSummaryResponse;
import backend.entity.Product;
import backend.repository.ProductRepository;
import backend.service.checkout.CheckoutOrderFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Curated home-page catalog: in-stock products ordered by rating, then paid sales.
 */
@Service
public class FeaturedProductService {

    static final List<String> PAID_STATUSES = List.of(
            CheckoutOrderFactory.ORDER_PAID,
            CheckoutOrderFactory.ORDER_SHIPPED,
            CheckoutOrderFactory.ORDER_DELIVERED
    );

    private final ProductRepository productRepository;
    private final ProductMapper productMapper;
    private final ProductProperties productProperties;

    public FeaturedProductService(
            ProductRepository productRepository,
            ProductMapper productMapper,
            ProductProperties productProperties) {
        this.productRepository = productRepository;
        this.productMapper = productMapper;
        this.productProperties = productProperties;
    }

    /**
     * @return up to {@code app.product.featured-size} summaries, never soft-deleted or out of stock
     */
    @Transactional(readOnly = true)
    public List<ProductSummaryResponse> listFeatured() {
        int size = productProperties.getFeaturedSize();
        List<BigInteger> ids = productRepository.findFeaturedIds(PAID_STATUSES, PageRequest.of(0, size))
                .stream()
                .map(FeaturedProductService::toProductId)
                .toList();
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<BigInteger, Product> byId = productRepository.findWithCategoryByIdIn(ids).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        return ids.stream()
                .map(byId::get)
                .filter(Objects::nonNull)
                .map(productMapper::toSummary)
                .toList();
    }

    /**
     * Native {@code BIGINT} scalars arrive as {@link Long} from JDBC, not {@link BigInteger}.
     */
    private static BigInteger toProductId(Number raw) {
        if (raw instanceof BigInteger id) {
            return id;
        }
        return BigInteger.valueOf(raw.longValue());
    }
}
