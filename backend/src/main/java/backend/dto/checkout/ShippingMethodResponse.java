package backend.dto.checkout;

import java.math.BigDecimal;

/**
 * One configured shipping option shown on the checkout page.
 */
public record ShippingMethodResponse(
        String code,
        String label,
        BigDecimal amount
) {
}
