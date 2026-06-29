package backend.security.twofactor;

import static org.assertj.core.api.Assertions.assertThat;

import backend.config.TwoFactorProperties;
import java.util.Base64;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TwoFactorSecretEncryptorTest {

    private TwoFactorSecretEncryptor encryptor;

    @BeforeEach
    void setUp() {
        TwoFactorProperties properties = new TwoFactorProperties();
        properties.setEncryptionKey(Base64.getEncoder().encodeToString(new byte[32]));
        encryptor = new TwoFactorSecretEncryptor(properties);
    }

    @Test
    void decryptReversesEncrypt() {
        String plaintext = "JBSWY3DPEHPK3PXP";
        assertThat(encryptor.decrypt(encryptor.encrypt(plaintext))).isEqualTo(plaintext);
    }

    @Test
    void ciphertextDiffersFromPlaintextAndIsNonDeterministic() {
        String plaintext = "JBSWY3DPEHPK3PXP";
        String first = encryptor.encrypt(plaintext);
        String second = encryptor.encrypt(plaintext);
        assertThat(first).isNotEqualTo(plaintext);
        assertThat(first).isNotEqualTo(second);
    }
}
