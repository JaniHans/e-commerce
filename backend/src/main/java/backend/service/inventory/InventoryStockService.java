package backend.service.inventory;

import backend.entity.CartItem;
import backend.entity.OrderItem;
import backend.entity.Product;
import backend.exception.InsufficientStockException;
import backend.exception.ResourceNotFoundException;
import backend.repository.ProductRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.util.List;
import java.util.TreeMap;

/**
 * Holds and releases {@code product.stock_quantity} during checkout.
 * <p>
 * Decrement runs in the place-order transaction before Stripe create.
 * Restore runs only on the first {@code pending → cancelled} payment failure.
 * </p>
 */
@Slf4j
@Service
public class InventoryStockService {

    private final ProductRepository productRepository;

    public InventoryStockService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /**
     * Locks products in id order and decrements with a guarded UPDATE.
     *
     * @param items cart lines (same product ids are summed)
     * @throws InsufficientStockException if any guarded UPDATE matches zero rows
     */
    @Transactional
    public void decrementForCartItems(List<CartItem> items) {
        decrement(aggregateCart(items));
    }

    /**
     * Returns held units after a failed or cancelled payment.
     *
     * @param items order lines captured at checkout
     */
    @Transactional
    public void restoreForOrderItems(List<OrderItem> items) {
        restore(aggregateOrder(items));
    }

    @Transactional
    public void decrement(List<StockLine> lines) {
        for (StockLine line : sorted(lines)) {
            productRepository.findByIdForUpdate(line.productId())
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
            int updated = productRepository.decrementIfAvailable(line.productId(), line.quantity());
            if (updated == 0) {
                throw new InsufficientStockException("Requested quantity exceeds available stock");
            }
            log.info("Stock decremented [productId={}, qty={}]", line.productId(), line.quantity());
        }
    }

    @Transactional
    public void restore(List<StockLine> lines) {
        for (StockLine line : sorted(lines)) {
            Product product = productRepository.findByIdForUpdate(line.productId())
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
            productRepository.incrementStock(line.productId(), line.quantity());
            log.info("Stock restored [productId={}, qty={}, stockAfter={}]",
                    line.productId(), line.quantity(), product.getStockQuantity() + line.quantity());
        }
    }

    private static List<StockLine> sorted(List<StockLine> lines) {
        TreeMap<BigInteger, Long> byId = new TreeMap<>();
        for (StockLine line : lines) {
            if (line.productId() == null || line.quantity() <= 0) {
                continue;
            }
            byId.merge(line.productId(), line.quantity(), Long::sum);
        }
        return byId.entrySet().stream()
                .map(entry -> new StockLine(entry.getKey(), entry.getValue()))
                .toList();
    }

    private static List<StockLine> aggregateCart(List<CartItem> items) {
        return items.stream()
                .filter(item -> item.getProduct() != null && item.getProduct().getId() != null)
                .map(item -> new StockLine(item.getProduct().getId(), item.getQuantity()))
                .toList();
    }

    private static List<StockLine> aggregateOrder(List<OrderItem> items) {
        return items.stream()
                .filter(item -> item.getProduct() != null && item.getProduct().getId() != null)
                .map(item -> new StockLine(item.getProduct().getId(), item.getQuantity()))
                .toList();
    }
}
