package backend.service.cart;

import backend.entity.Product;
import backend.exception.InsufficientStockException;

/**
 * Shared stock ceiling used by cart mutations and checkout.
 * <p>
 * Stock is not decremented in SC-8.0; this only rejects quantities above
 * {@code product.stock_quantity}.
 * </p>
 */
public final class StockQuantityGuard {

    private StockQuantityGuard() {
    }

    /**
     * Rejects a quantity that exceeds available stock.
     *
     * @param product           catalog product (must not be {@code null})
     * @param requestedQuantity units the shopper wants after the mutation
     * @throws InsufficientStockException if {@code requestedQuantity} is greater than stock
     */
    public static void requireAvailable(Product product, long requestedQuantity) {
        if (requestedQuantity > product.getStockQuantity()) {
            throw new InsufficientStockException("Requested quantity exceeds available stock");
        }
    }
}
