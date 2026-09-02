package backend.service.product;

import backend.config.ProductProperties;
import backend.dto.product.DimensionsDto;
import backend.dto.product.ProductDetailResponse;
import backend.dto.product.ProductSummaryResponse;
import backend.entity.Product;
import org.springframework.stereotype.Component;

@Component
public class ProductMapper {

    private final DimensionConverter dimensionConverter;
    private final ProductImageStorageService productImageStorageService;
    private final ProductProperties productProperties;

    public ProductMapper(
            DimensionConverter dimensionConverter,
            ProductImageStorageService productImageStorageService,
            ProductProperties productProperties) {
        this.dimensionConverter = dimensionConverter;
        this.productImageStorageService = productImageStorageService;
        this.productProperties = productProperties;
    }

    public ProductSummaryResponse toSummary(Product product) {
        Long categoryId = product.getCategory() != null ? product.getCategory().getId() : null;
        String categoryName = product.getCategory() != null ? product.getCategory().getName() : null;

        return new ProductSummaryResponse(
                product.getId(),
                product.getName(),
                product.getPrice(),
                product.getBrand(),
                categoryId,
                categoryName,
                product.getRatingAvg(),
                product.getRatingCount(),
                productImageStorageService.buildPublicUrl(product.getImageObjectKey()),
                product.getStockQuantity() > 0,
                excerpt(product.getDescription(), productProperties.getDescriptionExcerptLength()),
                productImageStorageService.buildVariantUrls(product.getImageObjectKey())
        );
    }

    public ProductDetailResponse toDetail(Product product) {
        DimensionsDto dimensions = dimensionConverter.toDimensionsDto(product.getWeightGrams(), product.getDimension());
        Long categoryId = product.getCategory() != null ? product.getCategory().getId() : null;
        String categoryName = product.getCategory() != null ? product.getCategory().getName() : null;

        return new ProductDetailResponse(
                product.getId(),
                product.getName(),
                product.getDescription(),
                product.getPrice(),
                product.getStockQuantity(),
                product.getBrand(),
                categoryId,
                categoryName,
                product.getRatingAvg(),
                product.getRatingCount(),
                dimensions,
                productImageStorageService.buildPublicUrl(product.getImageObjectKey()),
                productImageStorageService.buildVariantUrls(product.getImageObjectKey())
        );
    }

    /**
     * Truncates on a word boundary when the description exceeds {@code maxLength}.
     *
     * @param description product description, possibly blank
     * @param maxLength   configured excerpt cap
     * @return excerpt, or {@code null} when there is no text
     */
    static String excerpt(String description, int maxLength) {
        if (description == null || description.isBlank()) {
            return null;
        }
        String trimmed = description.trim();
        if (trimmed.length() <= maxLength) {
            return trimmed;
        }
        String cut = trimmed.substring(0, maxLength);
        int lastSpace = cut.lastIndexOf(' ');
        if (lastSpace > 0) {
            cut = cut.substring(0, lastSpace);
        }
        return cut + "…";
    }
}
