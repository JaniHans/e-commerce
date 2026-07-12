package backend.security.twofactor;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class Base32Test {

    @Test
    void encodesRfc4648TestVector() {
        assertThat(Base32.encode("foobar".getBytes(StandardCharsets.US_ASCII))).isEqualTo("MZXW6YTBOI");
    }

    @Test
    void decodeReversesEncode() {
        byte[] data = "foobar".getBytes(StandardCharsets.US_ASCII);
        assertThat(Base32.decode(Base32.encode(data))).isEqualTo(data);
    }

    @Test
    void decodeIsCaseInsensitiveAndIgnoresPadding() {
        assertThat(Base32.decode("mzxw6ytboi===")).isEqualTo("foobar".getBytes(StandardCharsets.US_ASCII));
    }
}
