package backend.security.crypto;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * JPA converter for PII string columns that will be encrypted at rest in SC-11.0.
 * <p>
 * In SC-8.0 {@link NoOpFieldEncryptor} makes this an identity mapping.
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
