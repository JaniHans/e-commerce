package backend.security.crypto;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * JPA converter for encrypted string columns.
 * <p>
 * Entities use {@link EncryptedStringUserType} so Hibernate dirty-checks plaintext.
 * This converter remains for tests and any non-entity mapping that needs the same
 * {@link CryptoSupport} round-trip.
 * </p>
 */
@Converter(autoApply = false)
public class EncryptedStringConverter implements AttributeConverter<String, String> {

    @Override
    public String convertToDatabaseColumn(String attribute) {
        return CryptoSupport.encrypt(attribute);
    }

    @Override
    public String convertToEntityAttribute(String dbData) {
        return CryptoSupport.decrypt(dbData);
    }
}
