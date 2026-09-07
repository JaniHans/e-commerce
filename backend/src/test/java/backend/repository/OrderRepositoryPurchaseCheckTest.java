package backend.repository;

import static org.assertj.core.api.Assertions.assertThat;

import backend.config.OrderDataEncryptionConfig;
import backend.entity.Order;
import backend.entity.OrderItem;
import backend.entity.Product;
import backend.entity.User;
import backend.service.checkout.CheckoutOrderFactory;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Backs the review purchase check: only a settled order grants the right to review.
 */
@DataJpaTest
@Testcontainers
@ActiveProfiles("test")
@Import(OrderDataEncryptionConfig.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class OrderRepositoryPurchaseCheckTest {

    private static final List<String> PURCHASED_STATUSES = List.of(
            CheckoutOrderFactory.ORDER_PAID,
            CheckoutOrderFactory.ORDER_SHIPPED,
            CheckoutOrderFactory.ORDER_DELIVERED);

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void paidShippedAndDeliveredOrdersAllCountAsAPurchase() {
        User buyer = persistUser("settled-buyer");
        Product paid = persistProduct("paid-item");
        Product shipped = persistProduct("shipped-item");
        Product delivered = persistProduct("delivered-item");
        persistOrderWithItem(buyer, paid, CheckoutOrderFactory.ORDER_PAID);
        persistOrderWithItem(buyer, shipped, CheckoutOrderFactory.ORDER_SHIPPED);
        persistOrderWithItem(buyer, delivered, CheckoutOrderFactory.ORDER_DELIVERED);

        assertThat(orderRepository.existsPurchasedProduct(buyer.getId(), paid.getId(), PURCHASED_STATUSES)).isTrue();
        assertThat(orderRepository.existsPurchasedProduct(buyer.getId(), shipped.getId(), PURCHASED_STATUSES)).isTrue();
        assertThat(orderRepository.existsPurchasedProduct(buyer.getId(), delivered.getId(), PURCHASED_STATUSES))
                .isTrue();
    }

    @Test
    void pendingAndCancelledOrdersDoNotCountAsAPurchase() {
        User buyer = persistUser("unsettled-buyer");
        Product pending = persistProduct("pending-item");
        Product cancelled = persistProduct("cancelled-item");
        persistOrderWithItem(buyer, pending, CheckoutOrderFactory.ORDER_PENDING);
        persistOrderWithItem(buyer, cancelled, CheckoutOrderFactory.ORDER_CANCELLED);

        assertThat(orderRepository.existsPurchasedProduct(buyer.getId(), pending.getId(), PURCHASED_STATUSES))
                .isFalse();
        assertThat(orderRepository.existsPurchasedProduct(buyer.getId(), cancelled.getId(), PURCHASED_STATUSES))
                .isFalse();
    }

    @Test
    void anotherShoppersOrderGrantsNoRightToReview() {
        User buyer = persistUser("real-buyer");
        User stranger = persistUser("stranger");
        Product product = persistProduct("someone-elses-item");
        persistOrderWithItem(buyer, product, CheckoutOrderFactory.ORDER_PAID);

        assertThat(orderRepository.existsPurchasedProduct(stranger.getId(), product.getId(), PURCHASED_STATUSES))
                .isFalse();
    }

    @Test
    void batchLookupReturnsOnlyTheSettledProducts() {
        User buyer = persistUser("batch-buyer");
        Product paid = persistProduct("batch-paid");
        Product pending = persistProduct("batch-pending");
        Product never = persistProduct("batch-never");
        persistOrderWithItem(buyer, paid, CheckoutOrderFactory.ORDER_PAID);
        persistOrderWithItem(buyer, pending, CheckoutOrderFactory.ORDER_PENDING);

        assertThat(orderRepository.findPurchasedProductIds(
                buyer.getId(),
                List.of(paid.getId(), pending.getId(), never.getId()),
                PURCHASED_STATUSES))
                .containsExactly(paid.getId());
    }

    private User persistUser(String username) {
        User user = new User();
        user.setUsername(username);
        user.setEmail(username + "@example.test");
        user.setCreatedAt(Instant.parse("2026-08-01T09:00:00Z"));
        return userRepository.saveAndFlush(user);
    }

    private Product persistProduct(String name) {
        Product product = new Product();
        product.setName(name);
        product.setDescription("Purchase check fixture");
        product.setPrice(new BigDecimal("19.90"));
        product.setStockQuantity(10);
        product.setBrand("Test");
        product.setWeightGrams(200);
        product.setCreatedAt(Instant.parse("2026-08-01T09:00:00Z"));
        product.setUpdatedAt(Instant.parse("2026-08-01T09:00:00Z"));
        return productRepository.saveAndFlush(product);
    }

    private void persistOrderWithItem(User buyer, Product product, String status) {
        Instant now = Instant.parse("2026-08-02T10:00:00Z");
        Order order = new Order();
        order.setUser(buyer);
        order.setStatus(status);
        order.setCreatedAt(now);
        order.setUpdatedAt(now);
        order.setShippingMethod("standard");
        order.setShippingAmount(new BigDecimal("4.90"));

        OrderItem item = new OrderItem();
        item.setOrder(order);
        item.setProduct(product);
        item.setName(product.getName());
        item.setQuantity(1);
        item.setUnitPriceAtPurchase(product.getPrice());
        item.setCreatedAt(now);
        item.setUpdatedAt(now);
        item.setDiscountApplied(false);
        order.getOrderItems().add(item);

        orderRepository.saveAndFlush(order);
    }
}
