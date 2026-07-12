package backend.dto.product;

public record DimensionsDto(
        MetricDimensionsDto metric,
        ImperialDimensionsDto imperial
) {
}
