package backend.service.cart;

import backend.dto.cart.CartRecommendationResponse;
import backend.entity.Cart;
import backend.entity.CartItem;
import backend.entity.Product;
import backend.repository.ProductRepository;
import backend.service.product.ProductImageStorageService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.math.BigInteger;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Same-category catalog suggestions for the cart page. No extra tables.
 */
@Service
public class CartRecommendationService {

    static final int LIMIT = 4;

    private final ProductRepository productRepository;
    private final ProductImageStorageService productImageStorageService;

    public CartRecommendationService(
            ProductRepository productRepository,
            ProductImageStorageService productImageStorageService) {
        this.productRepository = productRepository;
        this.productImageStorageService = productImageStorageService;
    }

    /**
     * Returns up to {@value LIMIT} in-stock products sharing a cart line category.
     */
    public List<CartRecommendationResponse> recommend(Cart cart) {
        if (cart == null || cart.getCartItems() == null || cart.getCartItems().isEmpty()) {
            return List.of();
        }
        Set<Long> categoryIds = new HashSet<>();
        Set<BigInteger> excludeIds = new HashSet<>();
        for (CartItem item : cart.getCartItems()) {
            Product product = item.getProduct();
            if (product == null || product.getId() == null) {
                continue;
            }
            excludeIds.add(product.getId());
            if (product.getCategory() != null) {
                categoryIds.add(product.getCategory().getId());
            }
        }
        if (categoryIds.isEmpty() || excludeIds.isEmpty()) {
            return List.of();
        }
        return productRepository.findRecommended(categoryIds, excludeIds, PageRequest.of(0, LIMIT))
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private CartRecommendationResponse toResponse(Product product) {
        return new CartRecommendationResponse(
                product.getId(),
                product.getName(),
                product.getPrice(),
                productImageStorageService.buildPublicUrl(product.getImageObjectKey()),
                productImageStorageService.buildVariantUrls(product.getImageObjectKey())
        );
    }
}
