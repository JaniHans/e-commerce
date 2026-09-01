package backend.service.checkout;

import static org.assertj.core.api.Assertions.assertThat;

import backend.dto.checkout.OrderResponse;
import backend.dto.delivery.DeliveryOptionResponse;
import backend.entity.Order;
import backend.entity.OrderItem;
import backend.entity.Product;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class CheckoutOrderMapperTest {

    @Test
    void estimatedDeliveryDaysComeFromDeliveryOptionNotAHardcodedWindow() {
        Order order = orderWithStandardShipping();
        DeliveryOptionResponse option = option(3, 5, true);

        OrderResponse response = CheckoutOrderMapper.toResponse(order, option);

        assertThat(response.estimatedDeliveryDaysMin()).isEqualTo(3);
        assertThat(response.estimatedDeliveryDaysMax()).isEqualTo(5);
        assertThat(response.trackingNumber()).isNull();
    }

    @Test
    void inactiveDeliveryOptionStillSuppliesTheWindow() {
        Order order = orderWithStandardShipping();
        DeliveryOptionResponse deactivated = option(1, 2, false);

        OrderResponse response = CheckoutOrderMapper.toResponse(order, deactivated);

        assertThat(deactivated.active()).isFalse();
        assertThat(response.estimatedDeliveryDaysMin()).isEqualTo(1);
        assertThat(response.estimatedDeliveryDaysMax()).isEqualTo(2);
    }

    @Test
    void missingDeliveryOptionLeavesTheWindowNull() {
        Order order = orderWithStandardShipping();
        order.setEstimatedDeliveryWindow("1-3 days");

        OrderResponse response = CheckoutOrderMapper.toResponse(order, (DeliveryOptionResponse) null);

        assertThat(response.estimatedDeliveryDaysMin()).isNull();
        assertThat(response.estimatedDeliveryDaysMax()).isNull();
    }

    private static Order orderWithStandardShipping() {
        Order order = new Order();
        order.setId(BigInteger.TEN);
        order.setStatus(CheckoutOrderFactory.ORDER_PAID);
        order.setCreatedAt(Instant.parse("2026-09-01T10:00:00Z"));
        order.setUpdatedAt(Instant.parse("2026-09-01T10:00:00Z"));
        order.setShippingMethod("standard");
        order.setShippingAmount(new BigDecimal("4.90"));
        OrderItem item = new OrderItem();
        Product product = new Product();
        product.setId(BigInteger.TWO);
        item.setProduct(product);
        item.setName("Candle");
        item.setQuantity(1);
        item.setUnitPriceAtPurchase(new BigDecimal("12.00"));
        order.setOrderItems(new ArrayList<>(List.of(item)));
        return order;
    }

    private static DeliveryOptionResponse option(int min, int max, boolean active) {
        return new DeliveryOptionResponse(
                1L,
                "standard",
                "Standard",
                new BigDecimal("4.90"),
                min,
                max,
                active,
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-01-01T00:00:00Z"));
    }
}
