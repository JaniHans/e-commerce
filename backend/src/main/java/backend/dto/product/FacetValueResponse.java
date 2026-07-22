package backend.dto.product;

import java.util.List;

public record FacetValueResponse(
        String value,
        long count
) {
}
