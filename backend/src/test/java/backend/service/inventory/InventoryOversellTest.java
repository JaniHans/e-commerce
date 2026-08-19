package backend.service.inventory;

import static org.assertj.core.api.Assertions.assertThat;

import backend.entity.Product;
import backend.exception.InsufficientStockException;
import backend.repository.ProductRepository;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@DataJpaTest
@Testcontainers
@ActiveProfiles("test")
@Import(InventoryStockService.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class InventoryOversellTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private InventoryStockService inventoryStockService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void concurrentDecrementDoesNotOversellStockOfOne() throws Exception {
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        BigInteger productId = transactionTemplate.execute(status -> {
            Product product = new Product();
            product.setName("Oversell mug");
            product.setDescription("Stock hold test");
            product.setPrice(new BigDecimal("9.50"));
            product.setStockQuantity(1);
            product.setBrand("Test");
            product.setWeightGrams(200);
            product.setCreatedAt(Instant.now());
            product.setUpdatedAt(Instant.now());
            return productRepository.saveAndFlush(product).getId();
        });

        AtomicInteger successes = new AtomicInteger();
        AtomicInteger conflicts = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Runnable task = () -> {
            try {
                start.await();
                transactionTemplate.executeWithoutResult(status ->
                        inventoryStockService.decrement(List.of(new StockLine(productId, 1))));
                successes.incrementAndGet();
            } catch (InsufficientStockException exception) {
                conflicts.incrementAndGet();
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
        };
        pool.submit(task);
        pool.submit(task);
        start.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(30, TimeUnit.SECONDS)).isTrue();

        long remaining = transactionTemplate.execute(status ->
                productRepository.findById(productId).orElseThrow().getStockQuantity());
        assertThat(successes.get()).isEqualTo(1);
        assertThat(conflicts.get()).isEqualTo(1);
        assertThat(remaining).isZero();
    }
}
