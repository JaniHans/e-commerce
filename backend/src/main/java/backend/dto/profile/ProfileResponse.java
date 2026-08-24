package backend.dto.profile;

import backend.dto.checkout.ShippingAddressResponse;

/**
 * Current account profile as returned to the client.
 * <p>
 * Empty strings mean the shopper has not filled that field yet. Password
 * material is never included. {@code passwordChanged} is true only on PUT when
 * the password hash was rotated and refresh tokens were revoked.
 * </p>
 */
public record ProfileResponse(
        String email,
        String firstName,
        String lastName,
        String phone,
        ShippingAddressResponse address,
        boolean passwordChanged
) {
}
