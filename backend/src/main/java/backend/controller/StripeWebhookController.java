package backend.controller;

import backend.service.payment.StripeWebhookService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Stripe webhook receiver. Authenticated by {@code Stripe-Signature} only.
 * Reads the raw body bytes so the signature matches Stripe's payload.
 */
@RestController
@RequestMapping("/api/payments/webhooks")
public class StripeWebhookController {

    private final StripeWebhookService stripeWebhookService;

    public StripeWebhookController(StripeWebhookService stripeWebhookService) {
        this.stripeWebhookService = stripeWebhookService;
    }

    @PostMapping(path = "/stripe")
    public ResponseEntity<Void> handleStripe(
            HttpServletRequest request,
            @RequestHeader(value = "Stripe-Signature", required = false) String signature)
            throws IOException {
        String payload = new String(request.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        stripeWebhookService.handle(payload, signature);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .build();
    }
}
