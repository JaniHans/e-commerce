package backend.service.inventory;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.entity.Product;
import backend.exception.InsufficientStockException;
import backend.repository.ProductRepository;
import java.math.BigInteger;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class InventoryStockServiceTest {

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private InventoryStockService inventoryStockService;

    @Test
    void decrementThrowsWhenGuardedUpdateMatchesZeroRows() {
        Product product = new Product();
        product.setId(BigInteger.ONE);
        product.setStockQuantity(0);
        when(productRepository.findByIdForUpdate(BigInteger.ONE)).thenReturn(Optional.of(product));
        when(productRepository.decrementIfAvailable(BigInteger.ONE, 1)).thenReturn(0);

        assertThatThrownBy(() -> inventoryStockService.decrement(List.of(new StockLine(BigInteger.ONE, 1))))
                .isInstanceOf(InsufficientStockException.class);
    }

    @Test
    void decrementAndRestoreCallRepositoryInIdOrder() {
        Product first = new Product();
        first.setId(BigInteger.ONE);
        first.setStockQuantity(5);
        Product second = new Product();
        second.setId(BigInteger.TWO);
        second.setStockQuantity(5);
        when(productRepository.findByIdForUpdate(BigInteger.ONE)).thenReturn(Optional.of(first));
        when(productRepository.findByIdForUpdate(BigInteger.TWO)).thenReturn(Optional.of(second));
        when(productRepository.decrementIfAvailable(BigInteger.ONE, 2)).thenReturn(1);
        when(productRepository.decrementIfAvailable(BigInteger.TWO, 1)).thenReturn(1);
        when(productRepository.incrementStock(BigInteger.ONE, 2)).thenReturn(1);
        when(productRepository.incrementStock(BigInteger.TWO, 1)).thenReturn(1);

        inventoryStockService.decrement(List.of(
                new StockLine(BigInteger.TWO, 1),
                new StockLine(BigInteger.ONE, 2)));
        inventoryStockService.restore(List.of(
                new StockLine(BigInteger.TWO, 1),
                new StockLine(BigInteger.ONE, 2)));

        verify(productRepository).decrementIfAvailable(BigInteger.ONE, 2);
        verify(productRepository).decrementIfAvailable(BigInteger.TWO, 1);
        verify(productRepository).incrementStock(BigInteger.ONE, 2);
        verify(productRepository).incrementStock(BigInteger.TWO, 1);
    }
}
