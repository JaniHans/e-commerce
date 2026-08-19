package backend.service.cart;

import backend.entity.Cart;
import backend.entity.CartItem;
import backend.entity.Product;
import backend.repository.CartRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Moves guest cart lines into the signed-in cart, capping quantities to stock.
 */
@Service
public class CartMergeService {

    static final String QUANTITY_CAPPED =
            "Some items were reduced to available stock when your guest cart was merged.";

    private final CartRepository cartRepository;

    public CartMergeService(CartRepository cartRepository) {
        this.cartRepository = cartRepository;
    }

    /**
     * Sums matching products, caps at stock, deletes the guest cart.
     *
     * @return user-facing warnings (empty when every line fit)
     */
    List<String> mergeGuestIntoUserCart(Cart userCart, UUID guestToken) {
        Optional<Cart> guestCartOpt = cartRepository.findByGuestToken(guestToken);
        if (guestCartOpt.isEmpty()) {
            return List.of();
        }
        Cart guestCart = guestCartOpt.get();
        Instant now = Instant.now();
        boolean capped = false;
        List<CartItem> guestItems = new ArrayList<>(guestCart.getCartItems());
        for (CartItem guestItem : guestItems) {
            capped = mergeLine(userCart, guestItem, now) || capped;
        }
        guestCart.getCartItems().clear();
        cartRepository.delete(guestCart);
        userCart.setUpdatedAt(now);
        cartRepository.save(userCart);
        return capped ? List.of(QUANTITY_CAPPED) : List.of();
    }

    private static boolean mergeLine(Cart userCart, CartItem guestItem, Instant now) {
        Product product = guestItem.getProduct();
        if (product == null || product.getId() == null) {
            return false;
        }
        long available = Math.max(0, product.getStockQuantity());
        Optional<CartItem> existing = userCart.getCartItems().stream()
                .filter(item -> item.getProduct() != null
                        && product.getId().equals(item.getProduct().getId()))
                .findFirst();
        if (existing.isPresent()) {
            return mergeIntoExisting(existing.get(), guestItem, product, available, now);
        }
        return addGuestLine(userCart, guestItem, product, available, now);
    }

    private static boolean mergeIntoExisting(
            CartItem userItem,
            CartItem guestItem,
            Product product,
            long available,
            Instant now) {
        long combined = userItem.getQuantity() + guestItem.getQuantity();
        long next = Math.min(combined, available);
        boolean capped = next < combined;
        if (next <= 0) {
            return true;
        }
        userItem.setQuantity(next);
        userItem.setUpdatedAt(now);
        if (product.getDeletedAt() == null) {
            userItem.setUnitPriceAtPurchase(product.getPrice());
            userItem.setName(product.getName());
        }
        return capped;
    }

    private static boolean addGuestLine(
            Cart userCart,
            CartItem guestItem,
            Product product,
            long available,
            Instant now) {
        long next = Math.min(guestItem.getQuantity(), available);
        boolean capped = next < guestItem.getQuantity();
        if (next <= 0) {
            return true;
        }
        CartItem moved = new CartItem();
        moved.setCart(userCart);
        moved.setProduct(product);
        moved.setName(guestItem.getName());
        moved.setQuantity(next);
        moved.setUnitPriceAtPurchase(guestItem.getUnitPriceAtPurchase());
        moved.setCreatedAt(now);
        moved.setUpdatedAt(now);
        userCart.getCartItems().add(moved);
        return capped;
    }
}
