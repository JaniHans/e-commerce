package backend.service.contact;

import backend.dto.contact.ContactRequest;
import backend.service.CaptchaService;
import org.springframework.stereotype.Service;

/**
 * Verifies CAPTCHA then hands the contact form to the mail adapter.
 */
@Service
public class ContactService {

    private final CaptchaService captchaService;
    private final ContactEmailService contactEmailService;

    public ContactService(CaptchaService captchaService, ContactEmailService contactEmailService) {
        this.captchaService = captchaService;
        this.contactEmailService = contactEmailService;
    }

    /**
     * Accepts a validated contact form after CAPTCHA succeeds.
     *
     * @param request  validated body
     * @param remoteIp caller address for CAPTCHA scoring
     */
    public void submit(ContactRequest request, String remoteIp) {
        captchaService.verifyContact(request.getCaptchaToken(), remoteIp);
        contactEmailService.sendContactMessage(request);
    }
}
