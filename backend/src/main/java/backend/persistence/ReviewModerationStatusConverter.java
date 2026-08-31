package backend.persistence;

import backend.enums.ReviewModerationStatus;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.Locale;

/**
 * Persists {@link ReviewModerationStatus} as lowercase strings matching the Flyway check constraint.
 */
@Converter(autoApply = false)
public class ReviewModerationStatusConverter implements AttributeConverter<ReviewModerationStatus, String> {

    @Override
    public String convertToDatabaseColumn(ReviewModerationStatus attribute) {
        return attribute == null ? null : attribute.toWire();
    }

    @Override
    public ReviewModerationStatus convertToEntityAttribute(String dbData) {
        if (dbData == null || dbData.isBlank()) {
            return ReviewModerationStatus.APPROVED;
        }
        return ReviewModerationStatus.valueOf(dbData.trim().toUpperCase(Locale.ROOT));
    }
}
