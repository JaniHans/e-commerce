package backend.controller;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import backend.dto.checkout.OrderItemResponse;
import backend.dto.checkout.OrderResponse;
import backend.dto.checkout.OrderStatusUpdateResponse;
import backend.dto.checkout.ShippingAddressResponse;
import backend.dto.order.OrderListResponse;
import backend.enums.OrderSort;
import backend.exception.GlobalExceptionHandler;
import backend.exception.OrderNotCancellableException;
import backend.exception.ResourceNotFoundException;
import backend.service.order.OrderCancellationService;
import backend.service.order.OrderQueryService;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class OrderControllerTest {

    private OrderQueryService orderQueryService;
    private OrderCancellationService orderCancellationService;
    private MockMvc mockMvc;
    private UUID currentUserId;

    @BeforeEach
    void setUp() {
        orderQueryService = org.mockito.Mockito.mock(OrderQueryService.class);
        orderCancellationService = org.mockito.Mockito.mock(OrderCancellationService.class);
        currentUserId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .claim("sub", currentUserId.toString())
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new OrderController(orderQueryService, orderCancellationService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void listWithoutJwtReturnsUnauthorized() throws Exception {
        SecurityContextHolder.clearContext();

        mockMvc.perform(get("/api/orders"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void listReturnsItemsNotContentAndNoStoreCache() throws Exception {
        when(orderQueryService.list(
                        eq(currentUserId), eq(null), eq(OrderSort.DATE_DESC), eq(null), eq(null), eq(0), eq(20)))
                .thenReturn(new OrderListResponse(List.of(samplePendingOrder()), 0, 20, 1, 1));

        mockMvc.perform(get("/api/orders").param("sort", "date_desc"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.items[0].id").value(42))
                .andExpect(jsonPath("$.items[0].cancellable").value(true))
                .andExpect(jsonPath("$.content").doesNotExist())
                .andExpect(jsonPath("$.totalItems").value(1));
    }

    @Test
    void listForwardsStatusFilter() throws Exception {
        when(orderQueryService.list(
                        eq(currentUserId), eq("paid"), eq(OrderSort.DATE_DESC), eq(null), eq(null), eq(0), eq(20)))
                .thenReturn(new OrderListResponse(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/orders").param("status", "paid"))
                .andExpect(status().isOk());

        verify(orderQueryService).list(currentUserId, "paid", OrderSort.DATE_DESC, null, null, 0, 20);
    }

    @Test
    void listForwardsDateRange() throws Exception {
        Instant from = Instant.parse("2026-08-01T00:00:00Z");
        Instant to = Instant.parse("2026-08-21T23:59:59.999999999Z");
        when(orderQueryService.list(
                        eq(currentUserId), eq(null), eq(OrderSort.DATE_DESC), eq(from), eq(to), eq(0), eq(20)))
                .thenReturn(new OrderListResponse(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/orders").param("from", "2026-08-01").param("to", "2026-08-21"))
                .andExpect(status().isOk());

        verify(orderQueryService).list(currentUserId, null, OrderSort.DATE_DESC, from, to, 0, 20);
    }

    @Test
    void invalidSortReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/orders").param("sort", "price_desc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void invalidStatusReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/orders").param("status", "refunded"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getForeignOrderReturnsNotFound() throws Exception {
        when(orderQueryService.get(eq(currentUserId), eq(BigInteger.valueOf(99))))
                .thenThrow(new ResourceNotFoundException("Order not found"));

        mockMvc.perform(get("/api/orders/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Order not found"));
    }

    @Test
    void cancelPendingReturnsCancelledOrder() throws Exception {
        when(orderCancellationService.cancel(eq(currentUserId), eq(BigInteger.valueOf(42))))
                .thenReturn(sampleCancelledOrder());

        mockMvc.perform(post("/api/orders/42/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("cancelled"))
                .andExpect(jsonPath("$.cancellable").value(false))
                .andExpect(jsonPath("$.paymentClientSecret").doesNotExist());
    }

    @Test
    void cancelPaidReturnsConflict() throws Exception {
        when(orderCancellationService.cancel(eq(currentUserId), eq(BigInteger.valueOf(42))))
                .thenThrow(new OrderNotCancellableException());

        mockMvc.perform(post("/api/orders/42/cancel"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_CANCELLABLE"));
    }

    private static OrderResponse samplePendingOrder() {
        Instant created = Instant.parse("2026-08-16T12:00:00Z");
        return new OrderResponse(
                BigInteger.valueOf(42),
                "pending",
                List.of(new OrderItemResponse(
                        BigInteger.TEN, "Mug", 2, new BigDecimal("9.50"), new BigDecimal("19.00"))),
                new BigDecimal("19.00"),
                new BigDecimal("4.90"),
                new BigDecimal("23.90"),
                new ShippingAddressResponse("Narva mnt 1", "Tallinn", null, "10117", "EE"),
                "stripe",
                "pending",
                created,
                null,
                List.of(new OrderStatusUpdateResponse("pending", created)),
                true,
                null,
                3,
                5);
    }

    private static OrderResponse sampleCancelledOrder() {
        Instant created = Instant.parse("2026-08-16T12:00:00Z");
        Instant updated = Instant.parse("2026-08-16T12:10:00Z");
        return new OrderResponse(
                BigInteger.valueOf(42),
                "cancelled",
                List.of(new OrderItemResponse(
                        BigInteger.TEN, "Mug", 2, new BigDecimal("9.50"), new BigDecimal("19.00"))),
                new BigDecimal("19.00"),
                new BigDecimal("4.90"),
                new BigDecimal("23.90"),
                new ShippingAddressResponse("Narva mnt 1", "Tallinn", null, "10117", "EE"),
                "stripe",
                "failed",
                created,
                null,
                List.of(
                        new OrderStatusUpdateResponse("pending", created),
                        new OrderStatusUpdateResponse("cancelled", updated)),
                false,
                null,
                3,
                5);
    }
}
