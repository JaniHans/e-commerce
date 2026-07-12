package backend.service.product;

import backend.dto.product.ProductCreateRequest;
import backend.dto.product.ProductDetailResponse;
import backend.dto.product.ProductImageResponse;
import backend.dto.product.ProductUpdateRequest;
import backend.entity.Category;
import backend.entity.Product;
import backend.entity.ProductImage;
import backend.exception.ResourceNotFoundException;
import backend.repository.CategoryRepository;
import backend.repository.ProductImageRepository;
import backend.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigInteger;
import java.time.Instant;
import java.util.List;

@Service
public class ProductCommandService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final ProductImageRepository productImageRepository;
    private final DimensionConverter dimensionConverter;
    private final ProductImageStorageService productImageStorageService;
    private final ProductMapper productMapper;

    public ProductCommandService(
            ProductRepository productRepository,
            CategoryRepository categoryRepository,
            ProductImageRepository productImageRepository,
            DimensionConverter dimensionConverter,
            ProductImageStorageService productImageStorageService,
            ProductMapper productMapper) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.productImageRepository = productImageRepository;
        this.dimensionConverter = dimensionConverter;
        this.productImageStorageService = productImageStorageService;
        this.productMapper = productMapper;
    }

    @Transactional
    public ProductDetailResponse createProduct(ProductCreateRequest request) {
        Product product = new Product();
        product.setName(request.name());
        product.setDescription(request.description());
        product.setPrice(request.price());
        product.setStockQuantity(request.stockQuantity());
        product.setBrand(request.brand());
        product.setWeightGrams(request.weightGrams());
        product.setDimension(dimensionConverter.toEntity(request.lengthMm(), request.widthMm(), request.heightMm()));
        product.setCategory(resolveCategory(request.categoryId()));
        product.setCreatedAt(Instant.now());
        product.setUpdatedAt(Instant.now());
        Product saved = productRepository.save(product);
        return productMapper.toDetail(saved, List.of());
    }

    @Transactional
    public ProductDetailResponse updateProduct(BigInteger productId, ProductUpdateRequest request) {
        Product product = findActiveProduct(productId);
        if (request.name() != null) {
            product.setName(request.name());
        }
        if (request.description() != null) {
            product.setDescription(request.description());
        }
        if (request.price() != null) {
            product.setPrice(request.price());
        }
        if (request.stockQuantity() != null) {
            product.setStockQuantity(request.stockQuantity());
        }
        if (request.brand() != null) {
            product.setBrand(request.brand());
        }
        if (request.weightGrams() != null) {
            product.setWeightGrams(request.weightGrams());
        }
        if (request.lengthMm() != null || request.widthMm() != null || request.heightMm() != null) {
            Integer lengthMm = request.lengthMm() != null
                    ? request.lengthMm()
                    : product.getDimension() != null ? product.getDimension().getLengthMm() : null;
            Integer widthMm = request.widthMm() != null
                    ? request.widthMm()
                    : product.getDimension() != null ? product.getDimension().getWidthMm() : null;
            Integer heightMm = request.heightMm() != null
                    ? request.heightMm()
                    : product.getDimension() != null ? product.getDimension().getHeightMm() : null;
            product.setDimension(dimensionConverter.toEntity(lengthMm, widthMm, heightMm));
        }
        if (request.categoryId() != null) {
            product.setCategory(resolveCategory(request.categoryId()));
        }
        product.setUpdatedAt(Instant.now());
        Product saved = productRepository.save(product);
        return productMapper.toDetail(saved, loadImages(saved.getId()));
    }

    @Transactional
    public void deleteProduct(BigInteger productId) {
        Product product = findActiveProduct(productId);
        product.setDeletedAt(Instant.now());
        product.setUpdatedAt(Instant.now());
        productRepository.save(product);
    }

    @Transactional
    public ProductImageResponse uploadImage(BigInteger productId, MultipartFile file, String altText, boolean primary) {
        Product product = findActiveProduct(productId);
        if (primary) {
            clearPrimaryFlag(productId);
        }
        ProductImage image = productImageStorageService.store(product, file, altText, primary);
        return productMapper.toImageResponse(image);
    }

    @Transactional
    public void deleteImage(BigInteger productId, Long imageId) {
        findActiveProduct(productId);
        ProductImage image = productImageRepository.findByIdAndProductIdAndDeletedAtIsNull(imageId, productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product image not found"));
        productImageStorageService.deleteObject(image);
    }

    private Product findActiveProduct(BigInteger productId) {
        return productRepository.findById(productId)
                .filter(product -> product.getDeletedAt() == null)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
    }

    private Category resolveCategory(Long categoryId) {
        if (categoryId == null) {
            return null;
        }
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
    }

    private List<ProductImage> loadImages(BigInteger productId) {
        return productImageRepository.findByProductIdAndDeletedAtIsNullOrderBySortOrderAsc(productId);
    }

    private void clearPrimaryFlag(BigInteger productId) {
        List<ProductImage> images = productImageRepository.findByProductIdAndDeletedAtIsNullOrderBySortOrderAsc(productId);
        for (ProductImage image : images) {
            if (image.isPrimary()) {
                image.setPrimary(false);
                productImageRepository.save(image);
            }
        }
    }
}
