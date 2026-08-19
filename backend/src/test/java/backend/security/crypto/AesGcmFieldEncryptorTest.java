package backend.security.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import backend.config.OrderDataEncryptionProperties;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class AesGcmFieldEncryptorTest {

    private static final String TEST_KEY = Base64.getEncoder().encodeToString(new byte[32]);

    @Test
    void decryptReversesEncrypt() {
        AesGcmFieldEncryptor encryptor = encryptor(TEST_KEY);
        String plaintext = "shopper@example.test";
        assertThat(encryptor.decrypt(encryptor.encrypt(plaintext))).isEqualTo(plaintext);
    }

    @Test
    void ciphertextUsesPrefixAndIsNonDeterministic() {
        AesGcmFieldEncryptor encryptor = encryptor(TEST_KEY);
        String plaintext = "Narva mnt 1";
        String first = encryptor.encrypt(plaintext);
        String second = encryptor.encrypt(plaintext);
        assertThat(first).startsWith(AesGcmFieldEncryptor.VERSION_PREFIX);
        assertThat(first).isNotEqualTo(plaintext);
        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void encryptAndDecryptLeaveNullUnchanged() {
        AesGcmFieldEncryptor encryptor = encryptor(TEST_KEY);
        assertThat(encryptor.encrypt(null)).isNull();
        assertThat(encryptor.decrypt(null)).isNull();
    }

    @Test
    void decryptReturnsLegacyPlaintextWithoutPrefix() {
        AesGcmFieldEncryptor encryptor = encryptor(TEST_KEY);
        assertThat(encryptor.decrypt("shopper@example.test")).isEqualTo("shopper@example.test");
        assertThat(encryptor.decrypt("pi_legacy_plaintext")).isEqualTo("pi_legacy_plaintext");
    }

    @Test
    void decryptFailsClosedOnMalformedVersionedBlob() {
        AesGcmFieldEncryptor encryptor = encryptor(TEST_KEY);
        assertThatThrownBy(() -> encryptor.decrypt("v1:not-valid-ciphertext"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Unable to decrypt order data")
                .satisfies(exception -> assertThat(exception.getMessage()).doesNotContain(TEST_KEY));
    }

    @Test
    void constructorRejectsNon256BitKeyWithoutLoggingIt() {
        String shortKey = Base64.getEncoder().encodeToString("0123456789abcdef".getBytes(StandardCharsets.UTF_8));
        assertThatThrownBy(() -> encryptor(shortKey))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("app.order-data.encryption-key must be a Base64-encoded 256-bit AES key")
                .satisfies(exception -> {
                    assertThat(exception.getMessage()).doesNotContain(shortKey);
                    assertThat(exception.getMessage()).doesNotContain("0123456789abcdef");
                    assertThat(exception).hasNoCause();
                });
    }

    @Test
    void constructorRejectsInvalidBase64WithoutLoggingIt() {
        String invalidKey = "not-valid-base64%%%";
        assertThatThrownBy(() -> encryptor(invalidKey))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("app.order-data.encryption-key must be a Base64-encoded 256-bit AES key")
                .satisfies(exception -> assertThat(exception.getMessage()).doesNotContain(invalidKey));
    }

    private static AesGcmFieldEncryptor encryptor(String base64Key) {
        OrderDataEncryptionProperties properties = new OrderDataEncryptionProperties();
        properties.setEncryptionKey(base64Key);
        return new AesGcmFieldEncryptor(properties);
    }
}
