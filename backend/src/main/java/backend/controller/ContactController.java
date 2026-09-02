package backend.controller;

import backend.dto.contact.ContactRequest;
import backend.service.contact.ContactService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public contact form. CAPTCHA is enforced in {@link ContactService}.
 */
@RestController
@RequestMapping("/api")
public class ContactController {

    private final ContactService contactService;

    public ContactController(ContactService contactService) {
        this.contactService = contactService;
    }

    @PostMapping("/contact")
    public ResponseEntity<Void> submit(
            @RequestBody @Valid ContactRequest request,
            HttpServletRequest httpRequest) {
        contactService.submit(request, httpRequest.getRemoteAddr());
        return ResponseEntity.status(HttpStatus.ACCEPTED).build();
    }
}
