package backend.service.review;

import backend.repository.OrderRepository;
import backend.service.checkout.CheckoutOrderFactory;
import org.springframework.stereotype.Component;

import java.math.BigInteger;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Answers whether an account has bought a product, which is the precondition for reviewing it.
 * <p>
 * {@code shipped} counts as purchased: the money has changed hands, so waiting for the parcel
 * to be marked delivered would deny a legitimate buyer.
 * </p>
 */
@Component
public class ReviewPurchaseVerifier {

    static final List<String> PURCHASED_STATUSES = List.of(
            CheckoutOrderFactory.ORDER_PAID,
            CheckoutOrderFactory.ORDER_SHIPPED,
            CheckoutOrderFactory.ORDER_DELIVERED);

    private final OrderRepository orderRepository;

    public ReviewPurchaseVerifier(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    public boolean hasPurchased(UUID userId, BigInteger productId) {
        return orderRepository.existsPurchasedProduct(userId, productId, PURCHASED_STATUSES);
    }

    /**
     * @return the subset of {@code productIds} the account has purchased
     */
    public Set<BigInteger> purchasedProductIds(UUID userId, Collection<BigInteger> productIds) {
        if (productIds.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(orderRepository.findPurchasedProductIds(userId, productIds, PURCHASED_STATUSES));
    }
}
