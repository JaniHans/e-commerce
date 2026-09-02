package backend.service.contact;

import backend.dto.contact.ContactRequest;

/**
 * Delivers a validated contact-form message as plain text mail.
 */
public interface ContactEmailService {

    /**
     * Sends the visitor's message to the configured shop inbox.
     *
     * @param request validated name, email, subject, and message
     */
    void sendContactMessage(ContactRequest request);
}
