package backend.exception;

/**
 * Raised when a requested quantity exceeds {@code product.stock_quantity}.
 */
public class InsufficientStockException extends RuntimeException {

    public InsufficientStockException(String message) {
        super(message);
    }
}
