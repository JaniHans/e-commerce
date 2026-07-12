package backend.controller;

import backend.dto.product.ProductCreateRequest;
import backend.dto.product.ProductDetailResponse;
import backend.dto.product.ProductImageResponse;
import backend.dto.product.ProductUpdateRequest;
import backend.service.product.ProductCommandService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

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

    @PutMapping("/{productId}")
    public ResponseEntity<ProductDetailResponse> updateProduct(
            @PathVariable BigInteger productId,
            @RequestBody @Valid ProductUpdateRequest request) {
        return ResponseEntity.ok(productCommandService.updateProduct(productId, request));
    }

    @DeleteMapping("/{productId}")
    public ResponseEntity<Void> deleteProduct(@PathVariable BigInteger productId) {
        productCommandService.deleteProduct(productId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{productId}/images")
    public ResponseEntity<ProductImageResponse> uploadImage(
            @PathVariable BigInteger productId,
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) String altText,
            @RequestParam(defaultValue = "false") boolean primary) {
        ProductImageResponse response = productCommandService.uploadImage(productId, file, altText, primary);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @DeleteMapping("/{productId}/images/{imageId}")
    public ResponseEntity<Void> deleteImage(
            @PathVariable BigInteger productId,
            @PathVariable Long imageId) {
        productCommandService.deleteImage(productId, imageId);
        return ResponseEntity.noContent().build();
    }
}
