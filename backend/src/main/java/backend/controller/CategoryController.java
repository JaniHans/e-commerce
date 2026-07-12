package backend.controller;

import backend.dto.product.CategoryResponse;
import backend.dto.product.PageResponse;
import backend.dto.product.ProductSummaryResponse;
import backend.enums.ProductSort;
import backend.service.product.ProductQueryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final ProductQueryService productQueryService;

    public CategoryController(ProductQueryService productQueryService) {
        this.productQueryService = productQueryService;
    }

    @GetMapping
    public ResponseEntity<List<CategoryResponse>> listCategories() {
        return ResponseEntity.ok(productQueryService.listCategories());
    }

    @GetMapping("/{categoryId}/products")
    public ResponseEntity<PageResponse<ProductSummaryResponse>> listCategoryProducts(
            @PathVariable long categoryId,
            @RequestParam(required = false, defaultValue = "relevance") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(productQueryService.listProductsByCategory(
                categoryId,
                page,
                size,
                parseSort(sort)
        ));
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
