package backend.service.product;

import backend.dto.product.BulkProductRequest;
import backend.dto.product.BulkProductResponse;
import backend.dto.product.ProductCreateRequest;
import backend.dto.product.ProductDetailResponse;
import backend.dto.product.ProductPatchRequest;
import backend.entity.Category;
import backend.entity.Product;
import backend.exception.ResourceNotFoundException;
import backend.repository.CategoryRepository;
import backend.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class ProductCommandService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final DimensionConverter dimensionConverter;
    private final ProductMapper productMapper;

    public ProductCommandService(
            ProductRepository productRepository,
            CategoryRepository categoryRepository,
            DimensionConverter dimensionConverter,
            ProductMapper productMapper) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.dimensionConverter = dimensionConverter;
        this.productMapper = productMapper;
    }

    @Transactional
    public ProductDetailResponse createProduct(ProductCreateRequest request) {
        Product saved = productRepository.save(toNewProduct(request));
        return productMapper.toDetail(saved);
    }

    @Transactional
    public BulkProductResponse bulkCreateProducts(BulkProductRequest request) {
        List<ProductDetailResponse> created = new ArrayList<>();
        for (ProductCreateRequest item : request.products()) {
            Product saved = productRepository.save(toNewProduct(item));
            created.add(productMapper.toDetail(saved));
        }
        return new BulkProductResponse(created.size(), created);
    }

    @Transactional
    public ProductDetailResponse patchProduct(BigInteger productId, ProductPatchRequest request) {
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
        if (request.imageKey() != null) {
            product.setImageObjectKey(request.imageKey());
        }
        product.setUpdatedAt(Instant.now());
        Product saved = productRepository.save(product);
        return productMapper.toDetail(saved);
    }

    @Transactional
    public void deleteProduct(BigInteger productId) {
        Product product = findActiveProduct(productId);
        product.setDeletedAt(Instant.now());
        product.setUpdatedAt(Instant.now());
        productRepository.save(product);
    }

    private Product toNewProduct(ProductCreateRequest request) {
        Product product = new Product();
        product.setName(request.name());
        product.setDescription(request.description());
        product.setPrice(request.price());
        product.setStockQuantity(request.stockQuantity());
        product.setBrand(request.brand());
        product.setWeightGrams(request.weightGrams());
        product.setDimension(dimensionConverter.toEntity(request.lengthMm(), request.widthMm(), request.heightMm()));
        product.setCategory(resolveCategory(request.categoryId()));
        product.setImageObjectKey(request.imageKey());
        product.setCreatedAt(Instant.now());
        product.setUpdatedAt(Instant.now());
        return product;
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
}
