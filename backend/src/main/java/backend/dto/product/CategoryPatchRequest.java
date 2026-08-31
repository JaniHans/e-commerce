package backend.dto.product;

import jakarta.validation.constraints.Size;

public record CategoryPatchRequest(
        @Size(max = 255) String name
) {
}
