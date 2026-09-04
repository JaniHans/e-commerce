package backend.repository;

import static org.assertj.core.api.Assertions.assertThat;

import backend.config.OrderDataEncryptionConfig;
import backend.entity.Order;
import backend.entity.User;
import backend.service.checkout.CheckoutOrderFactory;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@DataJpaTest
@Testcontainers
@ActiveProfiles("test")
@Import(OrderDataEncryptionConfig.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class OrderRepositoryAdminGraphTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void findAllWithAdminGraphWithoutDateBoundsOrdersUnprocessedFirst() {
        User owner = persistOwner();
        Instant older = Instant.parse("2026-08-01T10:00:00Z");
        Instant newer = Instant.parse("2026-08-02T10:00:00Z");
        persistOrder(owner, CheckoutOrderFactory.ORDER_SHIPPED, newer);
        persistOrder(owner, CheckoutOrderFactory.ORDER_PENDING, older);
        persistOrder(owner, CheckoutOrderFactory.ORDER_PAID, newer);
        persistOrder(owner, CheckoutOrderFactory.ORDER_CANCELLED, older);

        Specification<Order> spec = OrderRepository.hasStatus(null)
                .and(OrderRepository.createdFrom(null))
                .and(OrderRepository.createdTo(null))
                .and(OrderRepository.unprocessedFirst());

        Page<Order> page = orderRepository.findAllWithAdminGraph(spec, PageRequest.of(0, 50));

        assertThat(page.getContent())
                .extracting(Order::getStatus)
                .containsExactly(
                        CheckoutOrderFactory.ORDER_PAID,
                        CheckoutOrderFactory.ORDER_PENDING,
                        CheckoutOrderFactory.ORDER_SHIPPED,
                        CheckoutOrderFactory.ORDER_CANCELLED);
    }

    private User persistOwner() {
        User user = new User();
        user.setUsername("admin-graph");
        user.setEmail("admin-graph@example.test");
        user.setCreatedAt(Instant.parse("2026-08-01T09:00:00Z"));
        return userRepository.saveAndFlush(user);
    }

    private void persistOrder(User owner, String status, Instant createdAt) {
        Order order = new Order();
        order.setStatus(status);
        order.setCreatedAt(createdAt);
        order.setUpdatedAt(createdAt);
        order.setShippingMethod("standard");
        order.setShippingAmount(new BigDecimal("4.90"));
        order.setUser(owner);
        orderRepository.saveAndFlush(order);
    }
}
