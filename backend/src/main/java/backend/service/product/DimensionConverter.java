package backend.service.product;

import backend.dto.product.DimensionsDto;
import backend.dto.product.ImperialDimensionsDto;
import backend.dto.product.MetricDimensionsDto;
import backend.entity.Dimension;
import org.springframework.stereotype.Component;

@Component
public class DimensionConverter {

    private static final double GRAMS_PER_OUNCE = 28.3495;
    private static final double MM_PER_INCH = 25.4;

    public DimensionsDto toDimensionsDto(int weightGrams, Dimension dimension) {
        Integer lengthMm = dimension != null ? dimension.getLengthMm() : null;
        Integer widthMm = dimension != null ? dimension.getWidthMm() : null;
        Integer heightMm = dimension != null ? dimension.getHeightMm() : null;

        MetricDimensionsDto metric = new MetricDimensionsDto(weightGrams, lengthMm, widthMm, heightMm);
        ImperialDimensionsDto imperial = new ImperialDimensionsDto(
                toOunces(weightGrams),
                toInches(lengthMm),
                toInches(widthMm),
                toInches(heightMm)
        );
        return new DimensionsDto(metric, imperial);
    }

    public Dimension toEntity(Integer lengthMm, Integer widthMm, Integer heightMm) {
        if (lengthMm == null && widthMm == null && heightMm == null) {
            return null;
        }
        Dimension dimension = new Dimension();
        dimension.setLengthMm(lengthMm);
        dimension.setWidthMm(widthMm);
        dimension.setHeightMm(heightMm);
        return dimension;
    }

    private Double toOunces(int grams) {
        return round(grams / GRAMS_PER_OUNCE);
    }

    private Double toInches(Integer millimeters) {
        if (millimeters == null) {
            return null;
        }
        return round(millimeters / MM_PER_INCH);
    }

    private double round(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
