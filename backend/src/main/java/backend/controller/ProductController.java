package backend.controller;

import backend.dto.product.FacetResponse;
import backend.dto.product.PageResponse;
import backend.dto.product.ProductDetailResponse;
import backend.dto.product.ProductSuggestionsResponse;
import backend.dto.product.ProductSummaryResponse;
import backend.enums.ProductSort;
import backend.service.product.FeaturedProductService;
import backend.service.product.ProductQueryService;
import backend.service.product.ProductSuggestionService;
import backend.service.product.RelatedProductService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductQueryService productQueryService;
    private final FeaturedProductService featuredProductService;
    private final RelatedProductService relatedProductService;
    private final ProductSuggestionService productSuggestionService;

    public ProductController(
            ProductQueryService productQueryService,
            FeaturedProductService featuredProductService,
            RelatedProductService relatedProductService,
            ProductSuggestionService productSuggestionService) {
        this.productQueryService = productQueryService;
        this.featuredProductService = featuredProductService;
        this.relatedProductService = relatedProductService;
        this.productSuggestionService = productSuggestionService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<ProductSummaryResponse>> listProducts(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String brand,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false, defaultValue = "relevance") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(productQueryService.searchProducts(
                q,
                brand,
                categoryId,
                minPrice,
                maxPrice,
                parseSort(sort),
                page,
                size
        ));
    }

    @GetMapping("/facets")
    public ResponseEntity<FacetResponse> getFacets(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String brand,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice) {
        return ResponseEntity.ok(productQueryService.getFacets(q, brand, categoryId, minPrice, maxPrice));
    }

    @GetMapping("/featured")
    public ResponseEntity<List<ProductSummaryResponse>> featured() {
        return ResponseEntity.ok(featuredProductService.listFeatured());
    }

    @GetMapping("/suggestions")
    public ResponseEntity<ProductSuggestionsResponse> suggestions(
            @RequestParam(required = false) String q) {
        return ResponseEntity.ok(productSuggestionService.suggest(q));
    }

    @GetMapping("/{productId}")
    public ResponseEntity<ProductDetailResponse> getProduct(@PathVariable BigInteger productId) {
        return ResponseEntity.ok(productQueryService.getProduct(productId));
    }

    @GetMapping("/{productId}/related")
    public ResponseEntity<List<ProductSummaryResponse>> related(@PathVariable BigInteger productId) {
        return ResponseEntity.ok(relatedProductService.listRelated(productId));
    }

    private ProductSort parseSort(String sort) {
        return switch (sort.toLowerCase()) {
            case "price_asc" -> ProductSort.PRICE_ASC;
            case "price_desc" -> ProductSort.PRICE_DESC;
            case "rating" -> ProductSort.RATING;
            case "relevance" -> ProductSort.RELEVANCE;
            default -> throw new IllegalArgumentException("Unsupported sort value: " + sort);
        };
    }
}
