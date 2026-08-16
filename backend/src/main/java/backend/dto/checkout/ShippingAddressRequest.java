package backend.dto.checkout;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Inline shipping address on {@link CheckoutRequest}. Snapshot-only; not an address-book id.
 */
public record ShippingAddressRequest(
        @NotBlank
        @Size(max = 255)
        String street,

        @NotBlank
        @Size(max = 100)
        String city,

        @Size(max = 100)
        String state,

        @NotBlank
        @Size(max = 32)
        String postalCode,

        @NotBlank
        @Pattern(regexp = "^[A-Za-z]{2}$", message = "Country must be an ISO 3166-1 alpha-2 code")
        String country
) {
}
