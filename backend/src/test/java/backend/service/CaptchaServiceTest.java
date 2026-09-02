package backend.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.config.CaptchaProperties;
import backend.exception.CaptchaVerificationException;
import backend.security.captcha.CaptchaVerificationResult;
import backend.security.captcha.CaptchaVerifier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.STRICT_STUBS)
class CaptchaServiceTest {

    @Mock
    private CaptchaVerifier captchaVerifier;

    private CaptchaProperties captchaProperties;
    private CaptchaService captchaService;

    @BeforeEach
    void setUp() {
        captchaProperties = new CaptchaProperties();
        captchaProperties.setMinimumScore(0.5);
        captchaService = new CaptchaService(captchaProperties, captchaVerifier);
    }

    @Test
    void skipsVerificationWhenDisabled() {
        captchaProperties.setEnabled(false);

        captchaService.verifyRegistration(null, "127.0.0.1");

        verify(captchaVerifier, never()).verify(null, "register", "127.0.0.1");
    }

    @Test
    void acceptsRegistrationWhenProviderActionAndScoreMatch() {
        captchaProperties.setEnabled(true);
        when(captchaVerifier.verify("token", "register", "127.0.0.1"))
                .thenReturn(CaptchaVerificationResult.success("register", 0.9));

        captchaService.verifyRegistration("token", "127.0.0.1");
    }

    @Test
    void rejectsMissingTokenWhenEnabled() {
        captchaProperties.setEnabled(true);

        assertThatThrownBy(() -> captchaService.verifyRegistration("", "127.0.0.1"))
                .isInstanceOf(CaptchaVerificationException.class);

        verify(captchaVerifier, never()).verify("", "register", "127.0.0.1");
    }

    @Test
    void rejectsMismatchedAction() {
        captchaProperties.setEnabled(true);
        when(captchaVerifier.verify("token", "register", "127.0.0.1"))
                .thenReturn(CaptchaVerificationResult.success("forgot_password", 0.9));

        assertThatThrownBy(() -> captchaService.verifyRegistration("token", "127.0.0.1"))
                .isInstanceOf(CaptchaVerificationException.class);
    }

    @Test
    void rejectsLowScore() {
        captchaProperties.setEnabled(true);
        when(captchaVerifier.verify("token", "forgot_password", "127.0.0.1"))
                .thenReturn(CaptchaVerificationResult.success("forgot_password", 0.4));

        assertThatThrownBy(() -> captchaService.verifyForgotPassword("token", "127.0.0.1"))
                .isInstanceOf(CaptchaVerificationException.class);
    }

    @Test
    void acceptsContactWhenProviderActionAndScoreMatch() {
        captchaProperties.setEnabled(true);
        when(captchaVerifier.verify("token", "contact", "127.0.0.1"))
                .thenReturn(CaptchaVerificationResult.success("contact", 0.9));

        captchaService.verifyContact("token", "127.0.0.1");
    }
}
