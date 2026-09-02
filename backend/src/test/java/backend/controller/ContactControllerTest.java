package backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import backend.dto.contact.ContactRequest;
import backend.exception.GlobalExceptionHandler;
import backend.service.contact.ContactService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

class ContactControllerTest {

    private ContactService contactService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        contactService = Mockito.mock(ContactService.class);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new ContactController(contactService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    void validPayloadReturnsAccepted() throws Exception {
        mockMvc.perform(post("/api/contact")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Ada",
                                  "email": "ada@example.test",
                                  "subject": "Stock question",
                                  "message": "Do you restock the pillar candle?",
                                  "captchaToken": "token"
                                }
                                """))
                .andExpect(status().isAccepted());

        verify(contactService).submit(any(ContactRequest.class), eq("127.0.0.1"));
    }

    @Test
    void malformedPayloadReturnsBadRequestWithoutSubmitting() throws Exception {
        mockMvc.perform(post("/api/contact")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "",
                                  "email": "not-an-email",
                                  "subject": "",
                                  "message": ""
                                }
                                """))
                .andExpect(status().isBadRequest());

        verify(contactService, never()).submit(any(ContactRequest.class), any());
    }
}
