package backend.security.crypto;

import static org.assertj.core.api.Assertions.assertThat;

import backend.config.OrderDataEncryptionProperties;
import java.util.Base64;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class EncryptedStringConverterTest {

    private final EncryptedStringConverter converter = new EncryptedStringConverter();

    @AfterEach
    void restoreNoOp() {
        CryptoSupport.setEncryptor(new NoOpFieldEncryptor());
    }

    @Test
    void roundTripWithAesGcmUsesPrefixAndRestoresPlaintext() {
        OrderDataEncryptionProperties properties = new OrderDataEncryptionProperties();
        properties.setEncryptionKey(Base64.getEncoder().encodeToString(new byte[32]));
        CryptoSupport.setEncryptor(new AesGcmFieldEncryptor(properties));

        String stored = converter.convertToDatabaseColumn("Tallinn");
        assertThat(stored).startsWith(AesGcmFieldEncryptor.VERSION_PREFIX);
        assertThat(stored).isNotEqualTo("Tallinn");
        assertThat(converter.convertToEntityAttribute(stored)).isEqualTo("Tallinn");
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
        assertThat(converter.convertToEntityAttribute(null)).isNull();
    }
}
