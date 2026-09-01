package backend.service.product;

import backend.config.ProductProperties;
import backend.dto.product.ProductSummaryResponse;
import backend.entity.Product;
import backend.exception.ResourceNotFoundException;
import backend.repository.ProductRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.util.List;

/**
 * Same-category in-stock suggestions for the product detail page.
 */
@Service
public class RelatedProductService {

    private final ProductRepository productRepository;
    private final ProductMapper productMapper;
    private final ProductProperties productProperties;

    public RelatedProductService(
            ProductRepository productRepository,
            ProductMapper productMapper,
            ProductProperties productProperties) {
        this.productRepository = productRepository;
        this.productMapper = productMapper;
        this.productProperties = productProperties;
    }

    /**
     * @param productId catalog product whose category drives the strip
     * @return related summaries, never including {@code productId}
     * @throws ResourceNotFoundException when the product is missing or soft-deleted
     */
    @Transactional(readOnly = true)
    public List<ProductSummaryResponse> listRelated(BigInteger productId) {
        Product product = productRepository.findById(productId)
                .filter(found -> found.getDeletedAt() == null)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        if (product.getCategory() == null) {
            return List.of();
        }
        int size = productProperties.getRelatedSize();
        return productRepository.findRecommended(
                        List.of(product.getCategory().getId()),
                        List.of(product.getId()),
                        PageRequest.of(0, size))
                .stream()
                .map(productMapper::toSummary)
                .toList();
    }
}
