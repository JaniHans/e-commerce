package backend.service.inventory;

import java.math.BigInteger;

/**
 * One catalog line to decrement or restore.
 *
 * @param productId catalog product id
 * @param quantity  units (must be positive)
 */
public record StockLine(BigInteger productId, long quantity) {
}
