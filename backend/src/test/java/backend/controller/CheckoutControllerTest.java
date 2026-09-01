package backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import backend.dto.cart.CartItemResponse;
import backend.dto.cart.CartResponse;
import backend.dto.checkout.CheckoutPrefill;
import backend.dto.checkout.CheckoutRequest;
import backend.dto.checkout.CheckoutSessionResponse;
import backend.dto.checkout.OrderItemResponse;
import backend.dto.checkout.OrderResponse;
import backend.dto.checkout.OrderStatusUpdateResponse;
import backend.dto.checkout.ShippingAddressResponse;
import backend.dto.checkout.ShippingMethodResponse;
import backend.exception.AddressValidationRejectedException;
import backend.exception.EmptyCartException;
import backend.exception.GlobalExceptionHandler;
import backend.exception.InsufficientStockException;
import backend.service.checkout.CheckoutService;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

class CheckoutControllerTest {

    private CheckoutService checkoutService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        checkoutService = org.mockito.Mockito.mock(CheckoutService.class);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new CheckoutController(checkoutService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    void getSessionReturnsPrefillAndNoStoreCache() throws Exception {
        when(checkoutService.getSession(any(), any())).thenReturn(sampleSession());

        mockMvc.perform(get("/api/checkout"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.prefill.email").value("shopper@example.test"))
                .andExpect(jsonPath("$.prefill.firstName").value(""))
                .andExpect(jsonPath("$.shippingMethods[0].code").value("standard"))
                .andExpect(jsonPath("$.paymentCurrency").value("eur"));
    }

    @Test
    void placeOrderReturnsCreated() throws Exception {
        when(checkoutService.placeOrder(any(CheckoutRequest.class), any(), any())).thenReturn(sampleOrder());

        mockMvc.perform(post("/api/checkout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isCreated())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.status").value("pending"))
                .andExpect(jsonPath("$.paymentStatus").value("pending"))
                .andExpect(jsonPath("$.total").value(23.90))
                .andExpect(jsonPath("$.paymentClientSecret").value("secret_test"));
    }

    @Test
    void emptyCartReturnsBadRequest() throws Exception {
        when(checkoutService.placeOrder(any(CheckoutRequest.class), any(), any()))
                .thenThrow(new EmptyCartException("Cart is empty"));

        mockMvc.perform(post("/api/checkout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Cart is empty"));
    }

    @Test
    void stockConflictReturnsConflict() throws Exception {
        when(checkoutService.placeOrder(any(CheckoutRequest.class), any(), any()))
                .thenThrow(new InsufficientStockException("Requested quantity exceeds available stock"));

        mockMvc.perform(post("/api/checkout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isConflict());
    }

    @Test
    void rejectedAddressReturnsUnprocessableEntity() throws Exception {
        when(checkoutService.placeOrder(any(CheckoutRequest.class), any(), any()))
                .thenThrow(new AddressValidationRejectedException(
                        "Address could not be validated",
                        Map.of("shippingAddress.street", "Address must resolve to a building (premise)")));

        mockMvc.perform(post("/api/checkout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors['shippingAddress.street']").exists());
    }

    @Test
    void googleOutageReturnsServiceUnavailable() throws Exception {
        when(checkoutService.placeOrder(any(CheckoutRequest.class), any(), any()))
                .thenThrow(new backend.exception.AddressValidationUnavailableException(
                        "Address validation service unavailable"));

        mockMvc.perform(post("/api/checkout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void invalidBodyReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/checkout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "not-an-email",
                                  "firstName": "",
                                  "lastName": "",
                                  "phone": "",
                                  "shippingMethod": "standard",
                                  "paymentMethod": "card"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void confirmPaymentReturnsOkWithoutClientSecret() throws Exception {
        when(checkoutService.confirmPayment(any(), any(), any())).thenReturn(samplePaidOrder());

        mockMvc.perform(post("/api/checkout/42/payments/confirm"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("paid"))
                .andExpect(jsonPath("$.paymentStatus").value("succeeded"))
                .andExpect(jsonPath("$.paymentClientSecret").doesNotExist());
    }

    @Test
    void paymentDeclineReturnsPaymentRequired() throws Exception {
        when(checkoutService.confirmPayment(any(), any(), any()))
                .thenThrow(new backend.exception.PaymentAuthorizationFailedException("Payment was not completed"));

        mockMvc.perform(post("/api/checkout/42/payments/confirm"))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.detail").value("Payment was not completed"));
    }

    @Test
    void insufficientFundsReturnsMappedCode() throws Exception {
        when(checkoutService.confirmPayment(any(), any(), any()))
                .thenThrow(new backend.exception.PaymentAuthorizationFailedException(
                        backend.service.payment.PaymentDeclineMapper.INSUFFICIENT_FUNDS,
                        "Your card has insufficient funds"));

        mockMvc.perform(post("/api/checkout/42/payments/confirm"))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_FUNDS"))
                .andExpect(jsonPath("$.detail").value("Your card has insufficient funds"));
    }

    @Test
    void stripeTimeoutReturnsGatewayTimeout() throws Exception {
        when(checkoutService.placeOrder(any(CheckoutRequest.class), any(), any()))
                .thenThrow(new backend.exception.PaymentProviderUnavailableException(
                        backend.service.payment.PaymentDeclineMapper.GATEWAY_TIMEOUT,
                        "Payment gateway timed out. Please try again",
                        null));

        mockMvc.perform(post("/api/checkout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("GATEWAY_TIMEOUT"));
    }

    private static String validBody() {
        return """
                {
                  "email": "guest@example.test",
                  "firstName": "Ada",
                  "lastName": "Lovelace",
                  "phone": "+3725550000",
                  "shippingAddress": {
                    "street": "Narva mnt 1",
                    "city": "Tallinn",
                    "postalCode": "10117",
                    "country": "EE"
                  },
                  "shippingMethod": "standard",
                  "paymentMethod": "card"
                }
                """;
    }

    private static CheckoutSessionResponse sampleSession() {
        return new CheckoutSessionResponse(
                new CartResponse(
                        BigInteger.ONE,
                        List.of(new CartItemResponse(
                                BigInteger.valueOf(5),
                                BigInteger.TEN,
                                "Mug",
                                2,
                                new BigDecimal("9.50"),
                                new BigDecimal("19.00"),
                                null
                        )),
                        new BigDecimal("19.00")
                ),
                List.of(new ShippingMethodResponse("standard", "Standard", new BigDecimal("4.90"))),
                List.of("EE", "FI"),
                new CheckoutPrefill("shopper@example.test", "", "", "", new ShippingAddressResponse("", "", "", "", "")),
                "eur"
        );
    }

    private static OrderResponse sampleOrder() {
        return new OrderResponse(
                BigInteger.valueOf(42),
                "pending",
                List.of(new OrderItemResponse(
                        BigInteger.TEN,
                        "Mug",
                        2,
                        new BigDecimal("9.50"),
                        new BigDecimal("19.00")
                )),
                new BigDecimal("19.00"),
                new BigDecimal("4.90"),
                new BigDecimal("23.90"),
                new ShippingAddressResponse("Narva mnt 1", "Tallinn", null, "10117", "EE"),
                "card",
                "pending",
                Instant.parse("2026-08-16T12:00:00Z"),
                "secret_test",
                List.of(new OrderStatusUpdateResponse(
                        "pending", Instant.parse("2026-08-16T12:00:00Z"))),
                true,
                null,
                3,
                5
        );
    }

    private static OrderResponse samplePaidOrder() {
        return new OrderResponse(
                BigInteger.valueOf(42),
                "paid",
                List.of(new OrderItemResponse(
                        BigInteger.TEN,
                        "Mug",
                        2,
                        new BigDecimal("9.50"),
                        new BigDecimal("19.00")
                )),
                new BigDecimal("19.00"),
                new BigDecimal("4.90"),
                new BigDecimal("23.90"),
                new ShippingAddressResponse("Narva mnt 1", "Tallinn", null, "10117", "EE"),
                "stripe",
                "succeeded",
                Instant.parse("2026-08-16T12:00:00Z"),
                null,
                List.of(
                        new OrderStatusUpdateResponse(
                                "pending", Instant.parse("2026-08-16T12:00:00Z")),
                        new OrderStatusUpdateResponse(
                                "paid", Instant.parse("2026-08-16T12:05:00Z"))
                ),
                true,
                null,
                3,
                5
        );
    }
}
