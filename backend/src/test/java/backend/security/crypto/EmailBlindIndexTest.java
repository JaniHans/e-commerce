package backend.security.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import backend.config.OrderDataEncryptionProperties;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class EmailBlindIndexTest {

    private static final String TEST_KEY = Base64.getEncoder().encodeToString(new byte[32]);

    @Test
    void hashIsDeterministicAndNormalizesEmail() {
        EmailBlindIndex index = index(TEST_KEY);

        String first = index.hash(" Shopper@Example.Test ");
        String second = index.hash("shopper@example.test");

        assertThat(first)
                .isEqualTo(second)
                .doesNotContain("shopper@example.test");
        assertThat(index.matches("SHOPPER@example.test", first)).isTrue();
    }

    @Test
    void differentEmailsHaveDifferentHashes() {
        EmailBlindIndex index = index(TEST_KEY);

        assertThat(index.hash("first@example.test"))
                .isNotEqualTo(index.hash("second@example.test"));
    }

    @Test
    void constructorRejectsInvalidKeyWithoutExposingIt() {
        String invalidKey = Base64.getEncoder()
                .encodeToString("too-short".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> index(invalidKey))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("app.order-data.encryption-key must be a Base64-encoded 256-bit key")
                .satisfies(exception -> assertThat(exception.getMessage()).doesNotContain(invalidKey));
    }

    private static EmailBlindIndex index(String key) {
        OrderDataEncryptionProperties properties = new OrderDataEncryptionProperties();
        properties.setEncryptionKey(key);
        return new EmailBlindIndex(properties);
    }
}
