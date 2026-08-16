package backend.service.checkout;

import static org.assertj.core.api.Assertions.assertThat;

import backend.entity.CartItem;
import backend.entity.Product;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;
import org.junit.jupiter.api.Test;

class OrderTotalsTest {

    @Test
    void totalEqualsLineSumsPlusShipping() {
        CartItem mug = line("Mug", "10.00", 2);
        CartItem plate = line("Plate", "3.50", 1);
        BigDecimal subtotal = OrderTotals.subtotal(List.of(mug, plate));
        BigDecimal shipping = new BigDecimal("4.90");

        assertThat(subtotal).isEqualByComparingTo("23.50");
        assertThat(OrderTotals.total(subtotal, shipping)).isEqualByComparingTo("28.40");
    }

    private static CartItem line(String name, String price, long quantity) {
        Product product = new Product();
        product.setId(BigInteger.ONE);
        product.setName(name);
        product.setPrice(new BigDecimal(price));
        product.setStockQuantity(10);
        CartItem item = new CartItem();
        item.setProduct(product);
        item.setName(name);
        item.setQuantity(quantity);
        item.setUnitPriceAtPurchase(product.getPrice());
        return item;
    }
}
