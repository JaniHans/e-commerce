package backend.dto.checkout;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body for {@code POST /api/checkout}. Does not include card PAN/CVV.
 */
public record CheckoutRequest(
        @NotBlank
        @Email
        @Size(max = 255)
        String email,

        @NotBlank
        @Size(max = 100)
        String firstName,

        @NotBlank
        @Size(max = 100)
        String lastName,

        @NotBlank
        @Size(max = 32)
        @Pattern(regexp = "^[+0-9][0-9\\s().-]{6,31}$", message = "Phone number format is invalid")
        String phone,

        @NotNull
        @Valid
        ShippingAddressRequest shippingAddress,

        @NotBlank
        @Pattern(regexp = "^(?i)(standard|express)$", message = "Shipping method must be standard or express")
        String shippingMethod,

        @NotBlank
        @Pattern(regexp = "^(?i)(card|paypal|manual)$", message = "Payment method must be card, paypal, or manual")
        String paymentMethod
) {
}
