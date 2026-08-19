package backend.security.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.config.OrderDataEncryptionProperties;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Base64;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class EncryptedStringUserTypeTest {

    private final EncryptedStringUserType userType = new EncryptedStringUserType();

    @BeforeEach
    void installAes() {
        OrderDataEncryptionProperties properties = new OrderDataEncryptionProperties();
        properties.setEncryptionKey(Base64.getEncoder().encodeToString(new byte[32]));
        CryptoSupport.setEncryptor(new AesGcmFieldEncryptor(properties));
    }

    @AfterEach
    void restoreNoOp() {
        CryptoSupport.setEncryptor(new NoOpFieldEncryptor());
    }

    @Test
    void equalsComparesPlaintextSoUnchangedFieldsAreNotDirty() {
        String firstCipher = CryptoSupport.encrypt("shopper@example.test");
        String secondCipher = CryptoSupport.encrypt("shopper@example.test");
        assertThat(firstCipher).isNotEqualTo(secondCipher);
        assertThat(userType.equals(
                CryptoSupport.decrypt(firstCipher),
                CryptoSupport.decrypt(secondCipher))).isTrue();
        assertThat(userType.equals("shopper@example.test", "other@example.test")).isFalse();
        assertThat(userType.isMutable()).isFalse();
    }

    @Test
    void nullSafeGetDecryptsStoredCiphertext() throws Exception {
        String stored = CryptoSupport.encrypt("Tallinn");
        ResultSet resultSet = mock(ResultSet.class);
        when(resultSet.getString(1)).thenReturn(stored);
        when(resultSet.wasNull()).thenReturn(false);

        assertThat(userType.nullSafeGet(resultSet, 1, null)).isEqualTo("Tallinn");
    }

    @Test
    void nullSafeSetWritesVersionedCiphertext() throws Exception {
        PreparedStatement statement = mock(PreparedStatement.class);
        userType.nullSafeSet(statement, "pi_test", 1, null);
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(statement).setString(eq(1), captor.capture());
        assertThat(captor.getValue()).startsWith(AesGcmFieldEncryptor.VERSION_PREFIX);
        assertThat(CryptoSupport.decrypt(captor.getValue())).isEqualTo("pi_test");
    }
}
