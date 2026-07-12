package backend.service.product;

import backend.dto.product.CategoryResponse;
import backend.dto.product.FacetResponse;
import backend.dto.product.FacetValueResponse;
import backend.dto.product.PageResponse;
import backend.dto.product.ProductDetailResponse;
import backend.dto.product.ProductSummaryResponse;
import backend.entity.Category;
import backend.entity.Product;
import backend.entity.ProductImage;
import backend.enums.ProductSort;
import backend.exception.ResourceNotFoundException;
import backend.repository.CategoryRepository;
import backend.repository.ProductImageRepository;
import backend.repository.ProductRepository;
import backend.spec.ProductSpecifications;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ProductQueryService {

    private static final int MAX_PAGE_SIZE = 50;

    private final ProductRepository productRepository;
    private final ProductImageRepository productImageRepository;
    private final CategoryRepository categoryRepository;
    private final ProductMapper productMapper;

    public ProductQueryService(
            ProductRepository productRepository,
            ProductImageRepository productImageRepository,
            CategoryRepository categoryRepository,
            ProductMapper productMapper) {
        this.productRepository = productRepository;
        this.productImageRepository = productImageRepository;
        this.categoryRepository = categoryRepository;
        this.productMapper = productMapper;
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductSummaryResponse> searchProducts(
            String query,
            String brand,
            Long categoryId,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            ProductSort sort,
            int page,
            int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        ProductSort safeSort = sort != null ? sort : ProductSort.RELEVANCE;

        Specification<Product> specification = ProductSpecifications.combine(
                ProductSpecifications.matchesQuery(query),
                ProductSpecifications.hasBrand(brand),
                ProductSpecifications.hasCategoryId(categoryId),
                ProductSpecifications.minPrice(minPrice),
                ProductSpecifications.maxPrice(maxPrice)
        );

        Page<Product> productPage = productRepository.findAll(
                specification,
                PageRequest.of(safePage, safeSize, toSort(safeSort))
        );

        List<ProductSummaryResponse> content = productPage.getContent().stream()
                .map(product -> productMapper.toSummary(product, loadImages(product.getId())))
                .toList();

        return new PageResponse<>(
                content,
                productPage.getNumber(),
                productPage.getSize(),
                productPage.getTotalElements(),
                productPage.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public ProductDetailResponse getProduct(BigInteger productId) {
        Product product = productRepository.findById(productId)
                .filter(found -> found.getDeletedAt() == null)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        return productMapper.toDetail(product, loadImages(productId));
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listCategories() {
        return categoryRepository.findAll(Sort.by("name")).stream()
                .map(this::toCategoryResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductSummaryResponse> listProductsByCategory(long categoryId, int page, int size, ProductSort sort) {
        categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
        return searchProducts(null, null, categoryId, null, null, sort, page, size);
    }

    @Transactional(readOnly = true)
    public FacetResponse getFacets(String query, String brand, Long categoryId, BigDecimal minPrice, BigDecimal maxPrice) {
        Specification<Product> specification = ProductSpecifications.combine(
                ProductSpecifications.matchesQuery(query),
                ProductSpecifications.hasBrand(brand),
                ProductSpecifications.hasCategoryId(categoryId),
                ProductSpecifications.minPrice(minPrice),
                ProductSpecifications.maxPrice(maxPrice)
        );

        List<Product> products = productRepository.findAll(specification);
        Map<String, Long> brandCounts = products.stream()
                .collect(Collectors.groupingBy(Product::getBrand, Collectors.counting()));
        Map<String, Long> categoryCounts = products.stream()
                .filter(product -> product.getCategory() != null)
                .collect(Collectors.groupingBy(product -> product.getCategory().getName(), Collectors.counting()));

        List<FacetValueResponse> brands = brandCounts.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> new FacetValueResponse(entry.getKey(), entry.getValue()))
                .toList();
        List<FacetValueResponse> categories = categoryCounts.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> new FacetValueResponse(entry.getKey(), entry.getValue()))
                .toList();

        return new FacetResponse(brands, categories);
    }

    private List<ProductImage> loadImages(BigInteger productId) {
        return productImageRepository.findByProductIdAndDeletedAtIsNullOrderBySortOrderAsc(productId);
    }

    private CategoryResponse toCategoryResponse(Category category) {
        Long parentId = category.getParent() != null ? category.getParent().getId() : null;
        return new CategoryResponse(category.getId(), category.getName(), parentId);
    }

    private Sort toSort(ProductSort sort) {
        return switch (sort) {
            case PRICE_ASC -> Sort.by(Sort.Direction.ASC, "price");
            case PRICE_DESC -> Sort.by(Sort.Direction.DESC, "price");
            case RATING -> Sort.by(Sort.Direction.DESC, "ratingAvg");
            case RELEVANCE -> Sort.by(Sort.Direction.ASC, "name");
        };
    }
}
