package backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import backend.dto.cart.AddCartItemRequest;
import backend.dto.cart.CartItemResponse;
import backend.dto.cart.CartResponse;
import backend.dto.cart.UpdateCartItemRequest;
import backend.exception.GlobalExceptionHandler;
import backend.exception.ResourceNotFoundException;
import backend.service.cart.CartService;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

class CartControllerTest {

    private CartService cartService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        cartService = org.mockito.Mockito.mock(CartService.class);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new CartController(cartService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    void getCartReturnsCartPayload() throws Exception {
        when(cartService.getCart(any(), any())).thenReturn(sampleCart());

        mockMvc.perform(get("/api/cart"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.subtotal").value(19.0))
                .andExpect(jsonPath("$.items[0].productName").value("Mug"))
                .andExpect(jsonPath("$.items[0].imageUrl").value("https://cdn.example/mug.jpg"));
    }

    @Test
    void addCartItemReturnsCreated() throws Exception {
        when(cartService.addItem(any(AddCartItemRequest.class), any(), any())).thenReturn(sampleCart());

        mockMvc.perform(post("/api/cart/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "productId": "10",
                                  "quantity": 2
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.items[0].quantity").value(2));
    }

    @Test
    void addCartItemValidationFailureReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/cart/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "productId": "10",
                                  "quantity": 0
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateCartItemReturnsUpdatedCart() throws Exception {
        when(cartService.updateItemQuantity(eq(BigInteger.valueOf(5)), any(UpdateCartItemRequest.class), any(), any()))
                .thenReturn(sampleCart());

        mockMvc.perform(patch("/api/cart/items/5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "quantity": 3
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void removeCartItemReturnsNoContent() throws Exception {
        mockMvc.perform(delete("/api/cart/items/5"))
                .andExpect(status().isNoContent());

        verify(cartService).removeItem(eq(BigInteger.valueOf(5)), any(), any());
    }

    @Test
    void removeForeignCartItemReturnsNotFound() throws Exception {
        doThrow(new ResourceNotFoundException("Cart item not found"))
                .when(cartService).removeItem(eq(BigInteger.valueOf(99)), any(), any());

        mockMvc.perform(delete("/api/cart/items/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Cart item not found"));
    }

    @Test
    void addUnknownProductReturnsNotFound() throws Exception {
        when(cartService.addItem(any(AddCartItemRequest.class), any(), any()))
                .thenThrow(new ResourceNotFoundException("Product not found"));

        mockMvc.perform(post("/api/cart/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "productId": "404",
                                  "quantity": 1
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Product not found"));
    }

    @Test
    void addItemWithInsufficientStockReturnsConflict() throws Exception {
        when(cartService.addItem(any(AddCartItemRequest.class), any(), any()))
                .thenThrow(new backend.exception.InsufficientStockException("Requested quantity exceeds available stock"));

        mockMvc.perform(post("/api/cart/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "productId": "10",
                                  "quantity": 9
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Insufficient stock"));
    }

    private static CartResponse sampleCart() {
        return new CartResponse(
                BigInteger.ONE,
                List.of(new CartItemResponse(
                        BigInteger.valueOf(5),
                        BigInteger.TEN,
                        "Mug",
                        2,
                        new BigDecimal("9.50"),
                        new BigDecimal("19.00"),
                        "https://cdn.example/mug.jpg"
                )),
                new BigDecimal("19.00")
        );
    }
}
