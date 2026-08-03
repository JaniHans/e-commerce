package backend.dto.cart;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record AddCartItemRequest(
        @NotBlank
        @Pattern(regexp = "^[0-9]+$")
        String productId,

        @NotNull
        @Min(1)
        Integer quantity
) {
}
