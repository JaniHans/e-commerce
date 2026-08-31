package backend.dto.product;

import java.util.List;

public record BulkProductRowFailure(
        int index,
        String message
) {
}
