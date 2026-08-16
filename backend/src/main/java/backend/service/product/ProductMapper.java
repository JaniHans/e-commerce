package backend.service.product;

import backend.dto.product.DimensionsDto;
import backend.dto.product.ProductDetailResponse;
import backend.dto.product.ProductSummaryResponse;
import backend.entity.Product;
import org.springframework.stereotype.Component;

@Component
public class ProductMapper {

    private final DimensionConverter dimensionConverter;
    private final ProductImageStorageService productImageStorageService;

    public ProductMapper(DimensionConverter dimensionConverter, ProductImageStorageService productImageStorageService) {
        this.dimensionConverter = dimensionConverter;
        this.productImageStorageService = productImageStorageService;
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
                product.getStockQuantity() > 0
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
                productImageStorageService.buildPublicUrl(product.getImageObjectKey())
        );
    }
}
