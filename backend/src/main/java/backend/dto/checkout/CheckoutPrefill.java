package backend.dto.checkout;

/**
 * Known contact and address values for the checkout form.
 * <p>
 * Empty strings mean the shopper must fill the field for this order. Checkout
 * never writes {@code Profile} or {@code app_user.address}.
 * </p>
 */
public record CheckoutPrefill(
        String email,
        String firstName,
        String lastName,
        String phone,
        ShippingAddressResponse shippingAddress
) {
}
