package backend.service.checkout;

import backend.entity.CartItem;
import backend.entity.Product;

import java.math.BigDecimal;
import java.util.List;

/**
 * Merchandise subtotal plus shipping.
 */
public final class OrderTotals {

    private OrderTotals() {
    }

    /**
     * Sums unit price × quantity using current catalog prices.
     *
     * @param items cart lines
     * @return merchandise subtotal
     */
    public static BigDecimal subtotal(List<CartItem> items) {
        return items.stream()
                .map(OrderTotals::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * @param subtotal merchandise total
     * @param shipping configured shipping amount
     * @return payable total
     */
    public static BigDecimal total(BigDecimal subtotal, BigDecimal shipping) {
        return subtotal.add(shipping);
    }

    /**
     * @param item cart line
     * @return line total at current catalog price
     */
    public static BigDecimal lineTotal(CartItem item) {
        Product product = item.getProduct();
        BigDecimal unit = product != null && product.getPrice() != null
                ? product.getPrice()
                : (item.getUnitPriceAtPurchase() != null ? item.getUnitPriceAtPurchase() : BigDecimal.ZERO);
        return unit.multiply(BigDecimal.valueOf(item.getQuantity()));
    }
}
