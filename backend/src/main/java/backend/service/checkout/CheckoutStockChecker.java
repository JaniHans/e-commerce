package backend.service.checkout;

import backend.entity.CartItem;
import backend.entity.Product;
import backend.exception.InsufficientStockException;
import backend.exception.ResourceNotFoundException;
import backend.service.cart.StockQuantityGuard;

import java.util.List;

/**
 * Re-checks catalog availability at order creation time.
 */
public final class CheckoutStockChecker {

    private CheckoutStockChecker() {
    }

    /**
     * Ensures every cart line still refers to a live product within stock.
     *
     * @param items cart lines to check
     * @throws ResourceNotFoundException  if a product is missing or soft-deleted
     * @throws InsufficientStockException if a line exceeds stock
     */
    public static void requirePurchasable(List<CartItem> items) {
        for (CartItem item : items) {
            Product product = item.getProduct();
            if (product == null || product.getId() == null || product.getDeletedAt() != null) {
                throw new ResourceNotFoundException("Product not found");
            }
            StockQuantityGuard.requireAvailable(product, item.getQuantity());
        }
    }
}
