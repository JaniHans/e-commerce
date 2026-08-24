package backend.dto.cart;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;

/**
 * Shopping cart payload including optional merge/expiry warnings and related products.
 */
public record CartResponse(
        BigInteger id,
        List<CartItemResponse> items,
        BigDecimal subtotal,
        List<String> warnings,
        List<CartRecommendationResponse> recommendations
) {
    public CartResponse {
        warnings = warnings == null ? List.of() : List.copyOf(warnings);
        recommendations = recommendations == null ? List.of() : List.copyOf(recommendations);
    }

    public CartResponse(BigInteger id, List<CartItemResponse> items, BigDecimal subtotal) {
        this(id, items, subtotal, List.of(), List.of());
    }
}
