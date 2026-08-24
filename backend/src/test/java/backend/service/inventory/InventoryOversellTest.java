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
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Slf4j
@DataJpaTest
@Testcontainers
@ActiveProfiles("test")
@Import(InventoryStockService.class)
@TestPropertySource(properties = "logging.level.backend.service.inventory=INFO")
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
        pool.submit(() -> purchase(transactionTemplate, productId, "A", start, successes, conflicts));
        pool.submit(() -> purchase(transactionTemplate, productId, "B", start, successes, conflicts));
        start.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(30, TimeUnit.SECONDS)).isTrue();

        long remaining = transactionTemplate.execute(status ->
                productRepository.findById(productId).orElseThrow().getStockQuantity());
        log.info("Result stock {} | {} successful, {} failed", remaining, successes.get(), conflicts.get());
        assertThat(successes.get()).isEqualTo(1);
        assertThat(conflicts.get()).isEqualTo(1);
        assertThat(remaining).isZero();
    }

    private void purchase(
            TransactionTemplate transactionTemplate,
            BigInteger productId,
            String buyer,
            CountDownLatch start,
            AtomicInteger successes,
            AtomicInteger conflicts) {
        try {
            start.await();
            log.info("Buyer {} tried to purchase stock with quantity 1 [productId={}]", buyer, productId);
            transactionTemplate.executeWithoutResult(status ->
                    inventoryStockService.decrement(List.of(new StockLine(productId, 1))));
            successes.incrementAndGet();
            log.info("Buyer {} successful", buyer);
        } catch (InsufficientStockException exception) {
            conflicts.incrementAndGet();
            log.info("Buyer {} failed: insufficient stock", buyer);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }
}
