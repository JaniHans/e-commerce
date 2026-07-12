package backend.dto.product;

import java.math.BigDecimal;

public record MetricDimensionsDto(
        Integer weightGrams,
        Integer lengthMm,
        Integer widthMm,
        Integer heightMm
) {
}
