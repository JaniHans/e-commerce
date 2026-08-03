package backend.controller;

import backend.dto.cart.AddCartItemRequest;
import backend.dto.cart.CartResponse;
import backend.dto.cart.UpdateCartItemRequest;
import backend.service.cart.CartService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigInteger;

/**
 * Shopping cart HTTP API (guest cookie or optional JWT).
 */
@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public ResponseEntity<CartResponse> getCart(HttpServletRequest request, HttpServletResponse response) {
        return ResponseEntity.ok(cartService.getCart(request, response));
    }

    @PostMapping("/items")
    public ResponseEntity<CartResponse> addCartItem(
            @Valid @RequestBody AddCartItemRequest body,
            HttpServletRequest request,
            HttpServletResponse response) {
        return ResponseEntity.status(HttpStatus.CREATED).body(cartService.addItem(body, request, response));
    }

    @PatchMapping("/items/{cartItemId}")
    public ResponseEntity<CartResponse> updateCartItemQuantity(
            @PathVariable BigInteger cartItemId,
            @Valid @RequestBody UpdateCartItemRequest body,
            HttpServletRequest request,
            HttpServletResponse response) {
        return ResponseEntity.ok(cartService.updateItemQuantity(cartItemId, body, request, response));
    }

    @DeleteMapping("/items/{cartItemId}")
    public ResponseEntity<Void> removeCartItem(
            @PathVariable BigInteger cartItemId,
            HttpServletRequest request,
            HttpServletResponse response) {
        cartService.removeItem(cartItemId, request, response);
        return ResponseEntity.noContent().build();
    }
}
