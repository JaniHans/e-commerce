package backend.dto.checkout;

/**
 * Shipping address as returned on session prefill and order confirmation.
 */
public record ShippingAddressResponse(
        String street,
        String city,
        String state,
        String postalCode,
        String country
) {
}
