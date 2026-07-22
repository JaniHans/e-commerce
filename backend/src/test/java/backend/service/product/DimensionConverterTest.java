package backend.service.product;

import backend.entity.Dimension;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DimensionConverterTest {

    private final DimensionConverter dimensionConverter = new DimensionConverter();

    @Test
    void convertsMetricAndImperialDimensions() {
        Dimension dimension = new Dimension();
        dimension.setLengthMm(254);
        dimension.setWidthMm(127);
        dimension.setHeightMm(51);

        var result = dimensionConverter.toDimensionsDto(454, dimension);

        assertThat(result.metric().weightGrams()).isEqualTo(454);
        assertThat(result.metric().lengthMm()).isEqualTo(254);
        assertThat(result.imperial().weightOz()).isEqualTo(16.0);
        assertThat(result.imperial().lengthIn()).isEqualTo(10.0);
        assertThat(result.imperial().widthIn()).isEqualTo(5.0);
        assertThat(result.imperial().heightIn()).isEqualTo(2.0);
    }
}
