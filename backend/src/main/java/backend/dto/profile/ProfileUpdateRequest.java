package backend.dto.profile;

import backend.dto.checkout.ShippingAddressRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Authenticated replacement of the current user's account profile.
 * <p>
 * {@code currentPassword} and {@code newPassword} are omitted or blank when the
 * caller is only filling name and address. Email or password changes require
 * the current password. Passwords are never echoed on the response.
 * </p>
 */
public record ProfileUpdateRequest(
        @NotBlank
        @Email
        @Size(min = 7, max = 64, message = "Email must be between 7 and 64 characters")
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
        ShippingAddressRequest address,

        @Size(max = 64)
        String currentPassword,

        @Size(max = 64)
        String newPassword
) {
}
