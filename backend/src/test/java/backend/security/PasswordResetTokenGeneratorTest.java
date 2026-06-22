package backend.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import backend.dto.login.user.GeneratedPasswordResetToken;
import backend.exception.PasswordResetException;
import org.junit.jupiter.api.Test;

class PasswordResetTokenGeneratorTest {

    private final PasswordResetTokenGenerator generator = new PasswordResetTokenGenerator();

    @Test
    void generatedTokenIsTransportSafeAndStoredHashDoesNotEqualRawToken() {
        GeneratedPasswordResetToken generatedToken = generator.generate();

        assertThat(generatedToken.transportToken()).matches("^[A-Za-z0-9_-]+$");
        assertThat(generatedToken.tokenHash()).isNotEqualTo(generatedToken.transportToken());
        assertThat(generator.hashTransportToken(generatedToken.transportToken()))
                .isEqualTo(generatedToken.tokenHash());
    }

    @Test
    void malformedTransportTokenIsRejectedAsInvalidResetToken() {
        assertThatThrownBy(() -> generator.hashTransportToken("not a valid base64 token"))
                .isInstanceOf(PasswordResetException.class)
                .hasMessage("Password reset link is invalid or expired");
    }
}
