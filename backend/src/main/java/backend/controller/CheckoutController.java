package backend.controller;

import backend.dto.checkout.CheckoutRequest;
import backend.dto.checkout.CheckoutSessionResponse;
import backend.dto.checkout.OrderResponse;
import backend.service.checkout.CheckoutService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigInteger;

/**
 * Checkout HTTP API (guest cookie or optional JWT). Responses are not stored in caches.
 */
@RestController
@RequestMapping("/api/checkout")
public class CheckoutController {

    private final CheckoutService checkoutService;

    public CheckoutController(CheckoutService checkoutService) {
        this.checkoutService = checkoutService;
    }

    @GetMapping
    public ResponseEntity<CheckoutSessionResponse> getSession(
            HttpServletRequest request,
            HttpServletResponse response) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(checkoutService.getSession(request, response));
    }

    @PostMapping
    public ResponseEntity<OrderResponse> placeOrder(
            @Valid @RequestBody CheckoutRequest body,
            HttpServletRequest request,
            HttpServletResponse response) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore())
                .body(checkoutService.placeOrder(body, request, response));
    }

    @PostMapping("/{orderId}/payments/confirm")
    public ResponseEntity<OrderResponse> confirmPayment(
            @PathVariable BigInteger orderId,
            HttpServletRequest request,
            HttpServletResponse response) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(checkoutService.confirmPayment(orderId, request, response));
    }
}
