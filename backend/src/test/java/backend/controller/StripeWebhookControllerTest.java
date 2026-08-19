package backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import backend.exception.GlobalExceptionHandler;
import backend.exception.InvalidStripeWebhookException;
import backend.service.payment.StripeWebhookService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class StripeWebhookControllerTest {

    private StripeWebhookService stripeWebhookService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        stripeWebhookService = org.mockito.Mockito.mock(StripeWebhookService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new StripeWebhookController(stripeWebhookService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void missingSignatureReturnsBadRequest() throws Exception {
        doThrow(new InvalidStripeWebhookException("Missing Stripe-Signature header"))
                .when(stripeWebhookService).handle(any(), any());

        mockMvc.perform(post("/api/payments/webhooks/stripe")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid webhook signature"));
    }

    @Test
    void validWebhookReturnsOk() throws Exception {
        when(stripeWebhookService.handle(any(), any())).thenReturn(true);

        mockMvc.perform(post("/api/payments/webhooks/stripe")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Stripe-Signature", "t=1,v1=test")
                        .content("{\"id\":\"evt_1\"}"))
                .andExpect(status().isOk());
        verify(stripeWebhookService).handle("{\"id\":\"evt_1\"}", "t=1,v1=test");
    }
}
