package backend.security.twofactor;

import static org.assertj.core.api.Assertions.assertThat;

import backend.config.TwoFactorProperties;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TotpServiceTest {

    private static final String RFC6238_SECRET =
            Base32.encode("12345678901234567890".getBytes(StandardCharsets.US_ASCII));

    private TotpService totpService;

    @BeforeEach
    void setUp() {
        TwoFactorProperties properties = new TwoFactorProperties();
        properties.setIssuer("NaturalMente Amati");
        properties.setTimeStepSeconds(30);
        properties.setCodeDigits(6);
        properties.setVerificationWindow(1);
        totpService = new TotpService(properties);
    }

    @Test
    void generatesRfc6238VectorAtFiftyNineSeconds() {
        assertThat(totpService.generateCode(RFC6238_SECRET, Instant.ofEpochSecond(59L))).isEqualTo("287082");
    }

    @Test
    void generatesRfc6238VectorAtLaterTimestamp() {
        assertThat(totpService.generateCode(RFC6238_SECRET, Instant.ofEpochSecond(1234567890L))).isEqualTo("005924");
    }

    @Test
    void verifiesCurrentCodeAndRejectsMalformedInput() {
        String current = totpService.generateCode(RFC6238_SECRET, Instant.now());
        assertThat(totpService.verifyCode(RFC6238_SECRET, current)).isTrue();
        assertThat(totpService.verifyCode(RFC6238_SECRET, "12")).isFalse();
        assertThat(totpService.verifyCode(RFC6238_SECRET, null)).isFalse();
    }

    @Test
    void buildsOtpAuthUriWithSecretAndIssuer() {
        String uri = totpService.buildOtpAuthUri("shopper@example.test", RFC6238_SECRET);
        assertThat(uri).startsWith("otpauth://totp/");
        assertThat(uri).contains("secret=" + RFC6238_SECRET);
        assertThat(uri).contains("algorithm=SHA1");
    }
}
