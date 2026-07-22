package backend.dto.product;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record BulkProductRequest(
        @NotEmpty @Valid List<ProductCreateRequest> products
) {
}
