package backend.service.contact;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import backend.dto.contact.ContactRequest;
import backend.exception.CaptchaVerificationException;
import backend.service.CaptchaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.STRICT_STUBS)
class ContactServiceTest {

    private static final String REMOTE_IP = "127.0.0.1";

    @Mock
    private CaptchaService captchaService;
    @Mock
    private ContactEmailService contactEmailService;

    private ContactService contactService;

    @BeforeEach
    void setUp() {
        contactService = new ContactService(captchaService, contactEmailService);
    }

    @Test
    void dispatchesEmailOnceWhenCaptchaPasses() {
        ContactRequest request = sampleRequest();

        contactService.submit(request, REMOTE_IP);

        verify(captchaService).verifyContact("captcha-token", REMOTE_IP);
        verify(contactEmailService).sendContactMessage(request);
    }

    @Test
    void rejectsCaptchaFailureWithoutSendingMail() {
        ContactRequest request = sampleRequest();
        org.mockito.Mockito.doThrow(new CaptchaVerificationException())
                .when(captchaService)
                .verifyContact("captcha-token", REMOTE_IP);

        assertThatThrownBy(() -> contactService.submit(request, REMOTE_IP))
                .isInstanceOf(CaptchaVerificationException.class);

        verify(contactEmailService, never()).sendContactMessage(request);
        verifyNoInteractions(contactEmailService);
    }

    private static ContactRequest sampleRequest() {
        return new ContactRequest(
                "Ada",
                "ada@example.test",
                "Stock question",
                "Do you restock the pillar candle?",
                "captcha-token");
    }
}
