package backend.dto.product;

import java.util.List;

public record FacetResponse(
        List<FacetValueResponse> brands,
        List<FacetValueResponse> categories
) {
}
