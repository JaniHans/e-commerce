package backend.service.cart;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import backend.entity.Product;
import backend.exception.InsufficientStockException;
import org.junit.jupiter.api.Test;

class StockQuantityGuardTest {

    @Test
    void requireAvailableRejectsQuantityAboveStock() {
        Product product = new Product();
        product.setStockQuantity(2);
        assertThatThrownBy(() -> StockQuantityGuard.requireAvailable(product, 3))
                .isInstanceOf(InsufficientStockException.class);
    }

    @Test
    void requireAvailableAllowsQuantityEqualToStock() {
        Product product = new Product();
        product.setStockQuantity(2);
        StockQuantityGuard.requireAvailable(product, 2);
    }
}
