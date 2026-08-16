package backend.dto.cart;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;

public record CartResponse(
        BigInteger id,
        List<CartItemResponse> items,
        BigDecimal subtotal
) {
}
