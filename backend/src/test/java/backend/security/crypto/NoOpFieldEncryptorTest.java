package backend.security.crypto;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class NoOpFieldEncryptorTest {

    private final NoOpFieldEncryptor encryptor = new NoOpFieldEncryptor();

    @Test
    void encryptAndDecryptAreIdentity() {
        assertThat(encryptor.encrypt("shopper@example.test")).isEqualTo("shopper@example.test");
        assertThat(encryptor.decrypt("shopper@example.test")).isEqualTo("shopper@example.test");
        assertThat(encryptor.encrypt(null)).isNull();
        assertThat(encryptor.decrypt(null)).isNull();
    }
}
