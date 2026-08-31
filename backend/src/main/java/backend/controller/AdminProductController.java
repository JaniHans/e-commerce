package backend.controller;

import backend.dto.product.BulkProductRequest;
import backend.dto.product.BulkProductResponse;
import backend.dto.product.ProductCreateRequest;
import backend.dto.product.ProductDetailResponse;
import backend.dto.product.ProductPatchRequest;
import backend.service.product.ProductCommandService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigInteger;
import java.net.URI;

@RestController
@RequestMapping("/api/admin/products")
public class AdminProductController {

    private final ProductCommandService productCommandService;

    public AdminProductController(ProductCommandService productCommandService) {
        this.productCommandService = productCommandService;
    }

    @PostMapping
    public ResponseEntity<ProductDetailResponse> createProduct(@RequestBody @Valid ProductCreateRequest request) {
        ProductDetailResponse response = productCommandService.createProduct(request);
        return ResponseEntity.created(URI.create("/api/products/" + response.id())).body(response);
    }

    @PostMapping("/bulk")
    public ResponseEntity<BulkProductResponse> bulkCreateProducts(@RequestBody @Valid BulkProductRequest request) {
        BulkProductResponse response = productCommandService.bulkCreateProducts(request);
        HttpStatus status = response.failures().isEmpty() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(response);
    }

    @PatchMapping("/{productId}")
    public ResponseEntity<ProductDetailResponse> patchProduct(
            @PathVariable BigInteger productId,
            @RequestBody @Valid ProductPatchRequest request) {
        return ResponseEntity.ok(productCommandService.patchProduct(productId, request));
    }

    @DeleteMapping("/{productId}")
    public ResponseEntity<Void> deleteProduct(@PathVariable BigInteger productId) {
        productCommandService.deleteProduct(productId);
        return ResponseEntity.noContent().build();
    }
}
