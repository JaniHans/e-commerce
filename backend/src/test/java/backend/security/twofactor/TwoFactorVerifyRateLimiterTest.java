package backend.security.twofactor;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import backend.config.TwoFactorProperties;
import backend.exception.TwoFactorRateLimitExceededException;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TwoFactorVerifyRateLimiterTest {

    private TwoFactorVerifyRateLimiter rateLimiter;

    @BeforeEach
    void setUp() {
        TwoFactorProperties properties = new TwoFactorProperties();
        properties.setVerifyRateLimitMaxAttempts(3);
        properties.setVerifyRateLimitWindow(Duration.ofMinutes(1));
        rateLimiter = new TwoFactorVerifyRateLimiter(properties);
    }

    @Test
    void allowsAttemptsUpToTheConfiguredCeiling() {
        assertThatCode(() -> {
            rateLimiter.checkAndRecord("1.2.3.4");
            rateLimiter.checkAndRecord("1.2.3.4");
            rateLimiter.checkAndRecord("1.2.3.4");
        }).doesNotThrowAnyException();
    }

    @Test
    void rejectsAttemptsBeyondTheCeilingForTheSameClient() {
        rateLimiter.checkAndRecord("1.2.3.4");
        rateLimiter.checkAndRecord("1.2.3.4");
        rateLimiter.checkAndRecord("1.2.3.4");

        assertThatThrownBy(() -> rateLimiter.checkAndRecord("1.2.3.4"))
                .isInstanceOf(TwoFactorRateLimitExceededException.class);
    }

    @Test
    void tracksDifferentClientsIndependently() {
        rateLimiter.checkAndRecord("1.2.3.4");
        rateLimiter.checkAndRecord("1.2.3.4");
        rateLimiter.checkAndRecord("1.2.3.4");

        assertThatCode(() -> rateLimiter.checkAndRecord("5.6.7.8")).doesNotThrowAnyException();
    }
}
