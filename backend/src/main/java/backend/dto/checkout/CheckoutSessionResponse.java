package backend.dto.checkout;

import backend.dto.cart.CartResponse;

import java.util.List;

/**
 * Payload for {@code GET /api/checkout}. Does not create a draft order.
 */
public record CheckoutSessionResponse(
        CartResponse cart,
        List<ShippingMethodResponse> shippingMethods,
        List<String> allowedCountries,
        CheckoutPrefill prefill,
        String paymentCurrency
) {
}
