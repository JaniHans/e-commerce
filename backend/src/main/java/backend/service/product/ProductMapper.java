package backend.service.product;

import backend.dto.product.DimensionsDto;
import backend.dto.product.ProductDetailResponse;
import backend.dto.product.ProductImageResponse;
import backend.dto.product.ProductSummaryResponse;
import backend.entity.Product;
import backend.entity.ProductImage;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ProductMapper {

    private final DimensionConverter dimensionConverter;
    private final ProductImageStorageService productImageStorageService;

    public ProductMapper(DimensionConverter dimensionConverter, ProductImageStorageService productImageStorageService) {
        this.dimensionConverter = dimensionConverter;
        this.productImageStorageService = productImageStorageService;
    }

    public ProductSummaryResponse toSummary(Product product, List<ProductImage> images) {
        String primaryImageUrl = images.stream()
                .filter(ProductImage::isPrimary)
                .findFirst()
                .or(() -> images.stream().findFirst())
                .map(image -> productImageStorageService.buildPublicUrl(image.getObjectKey()))
                .orElse(null);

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
                primaryImageUrl
        );
    }

    public ProductDetailResponse toDetail(Product product, List<ProductImage> images) {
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
                images.stream().map(this::toImageResponse).toList()
        );
    }

    public ProductImageResponse toImageResponse(ProductImage image) {
        return new ProductImageResponse(
                image.getId(),
                productImageStorageService.buildPublicUrl(image.getObjectKey()),
                image.getAltText(),
                image.getWidthPx(),
                image.getHeightPx(),
                image.isPrimary(),
                image.getSortOrder()
        );
    }
}
