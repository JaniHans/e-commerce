package backend.service.cart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import backend.dto.cart.CartRecommendationResponse;
import backend.entity.Cart;
import backend.entity.CartItem;
import backend.entity.Category;
import backend.entity.Product;
import backend.repository.ProductRepository;
import backend.service.product.ProductImageStorageService;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class CartRecommendationServiceTest {

    @Mock
    private ProductRepository productRepository;
    @Mock
    private ProductImageStorageService productImageStorageService;

    @InjectMocks
    private CartRecommendationService cartRecommendationService;

    @Test
    void recommendReturnsEmptyWhenCartIsEmpty() {
        Cart cart = new Cart();
        cart.setCartItems(new ArrayList<>());

        assertThat(cartRecommendationService.recommend(cart)).isEmpty();
    }

    @Test
    void recommendExcludesCartProductsAndMapsImage() {
        Category category = new Category();
        category.setId(3L);
        Product inCart = product(BigInteger.ONE, "In cart", category);
        Product suggested = product(BigInteger.TEN, "Suggested", category);
        Cart cart = new Cart();
        cart.setCartItems(new ArrayList<>());
        CartItem line = new CartItem();
        line.setProduct(inCart);
        cart.getCartItems().add(line);

        when(productRepository.findRecommended(eq(Set.of(3L)), eq(Set.of(BigInteger.ONE)), any(Pageable.class)))
                .thenReturn(List.of(suggested));
        when(productImageStorageService.buildPublicUrl("img.jpg")).thenReturn("https://cdn.example/img.jpg");

        List<CartRecommendationResponse> result = cartRecommendationService.recommend(cart);

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().productId()).isEqualByComparingTo(BigInteger.TEN);
        assertThat(result.getFirst().name()).isEqualTo("Suggested");
        assertThat(result.getFirst().imageUrl()).isEqualTo("https://cdn.example/img.jpg");
    }

    private static Product product(BigInteger id, String name, Category category) {
        Product product = new Product();
        product.setId(id);
        product.setName(name);
        product.setPrice(new BigDecimal("5.00"));
        product.setImageObjectKey("img.jpg");
        product.setStockQuantity(4);
        product.setCategory(category);
        return product;
    }
}
