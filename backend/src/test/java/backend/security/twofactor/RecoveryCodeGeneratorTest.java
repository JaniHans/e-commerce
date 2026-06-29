package backend.security.twofactor;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class RecoveryCodeGeneratorTest {

    private final RecoveryCodeGenerator generator = new RecoveryCodeGenerator();

    @Test
    void generatesRequestedNumberOfFormattedCodes() {
        List<String> codes = generator.generate(8);
        assertThat(codes).hasSize(8);
        assertThat(codes).allMatch(code -> code.matches("[A-Z2-7]{5}-[A-Z2-7]{5}"));
    }

    @Test
    void hashIsDeterministicAndIgnoresFormattingAndCase() {
        String hash = generator.hash("4F2K9-7QX3M");
        assertThat(generator.hash("4f2k9 7qx3m")).isEqualTo(hash);
        assertThat(generator.hash("4F2K97QX3M")).isEqualTo(hash);
    }

    @Test
    void differentCodesProduceDifferentHashes() {
        assertThat(generator.hash("AAAAA-BBBBB")).isNotEqualTo(generator.hash("CCCCC-DDDDD"));
    }
}
