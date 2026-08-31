package backend.dto.product;

import java.util.List;

public record BulkProductResponse(
        int created,
        List<ProductDetailResponse> products,
        List<BulkProductRowFailure> failures
) {
}
