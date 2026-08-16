package backend.security.crypto;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class EncryptedStringConverterTest {

    private final EncryptedStringConverter converter = new EncryptedStringConverter();

    @AfterEach
    void restoreNoOp() {
        CryptoSupport.setEncryptor(new NoOpFieldEncryptor());
    }

    @Test
    void roundTripLeavesPlaintextUnchangedWithNoOp() {
        CryptoSupport.setEncryptor(new NoOpFieldEncryptor());
        String stored = converter.convertToDatabaseColumn("Tallinn");
        assertThat(stored).isEqualTo("Tallinn");
        assertThat(converter.convertToEntityAttribute(stored)).isEqualTo("Tallinn");
    }
}
