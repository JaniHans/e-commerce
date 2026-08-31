package backend.controller;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import backend.dto.checkout.OrderItemResponse;
import backend.dto.checkout.OrderStatusUpdateResponse;
import backend.dto.checkout.ShippingAddressResponse;
import backend.dto.order.AdminOrderDetailResponse;
import backend.dto.order.AdminOrderListResponse;
import backend.dto.order.AdminOrderPatchRequest;
import backend.dto.order.AdminOrderSummaryResponse;
import backend.exception.GlobalExceptionHandler;
import backend.exception.OrderStatusConflictException;
import backend.service.order.AdminOrderCommandService;
import backend.service.order.AdminOrderQueryService;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class AdminOrderControllerTest {

    private AdminOrderQueryService adminOrderQueryService;
    private AdminOrderCommandService adminOrderCommandService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        adminOrderQueryService = org.mockito.Mockito.mock(AdminOrderQueryService.class);
        adminOrderCommandService = org.mockito.Mockito.mock(AdminOrderCommandService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new AdminOrderController(adminOrderQueryService, adminOrderCommandService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listReturnsNoStoreAndUnprocessedPayload() throws Exception {
        when(adminOrderQueryService.list(eq(null), eq(null), eq(null), eq(0), eq(20)))
                .thenReturn(new AdminOrderListResponse(List.of(sampleSummary()), 0, 20, 1, 1));

        mockMvc.perform(get("/api/admin/orders"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.items[0].guest").value(false))
                .andExpect(jsonPath("$.items[0].refundable").value(true))
                .andExpect(jsonPath("$.totalItems").value(1));
    }

    @Test
    void invalidStatusReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/admin/orders").param("status", "refunded"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void patchShippedReturnsUpdatedOrder() throws Exception {
        when(adminOrderCommandService.patch(eq(BigInteger.valueOf(42)), org.mockito.ArgumentMatchers.any()))
                .thenReturn(sampleDetail("shipped", false, false));

        mockMvc.perform(patch("/api/admin/orders/42")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"shipped\",\"trackingNumber\":\"EE123\",\"deliveryWindow\":\"1-3 days\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("shipped"))
                .andExpect(jsonPath("$.trackingNumber").value("EE123"));
    }

    @Test
    void invalidTransitionReturnsConflict() throws Exception {
        when(adminOrderCommandService.patch(eq(BigInteger.valueOf(42)), org.mockito.ArgumentMatchers.any()))
                .thenThrow(new OrderStatusConflictException());

        mockMvc.perform(patch("/api/admin/orders/42")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"delivered\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORDER_STATUS_CONFLICT"));
    }

    @Test
    void refundDelegatesToCommandService() throws Exception {
        when(adminOrderCommandService.refund(BigInteger.valueOf(42)))
                .thenReturn(sampleDetail("cancelled", false, false));

        mockMvc.perform(post("/api/admin/orders/42/refund"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("cancelled"));

        verify(adminOrderCommandService).refund(BigInteger.valueOf(42));
    }

    private static AdminOrderSummaryResponse sampleSummary() {
        return new AdminOrderSummaryResponse(
                BigInteger.valueOf(42),
                "paid",
                Instant.parse("2026-08-16T12:00:00Z"),
                new BigDecimal("23.90"),
                "shopper@example.test",
                "Ada Shopper",
                false,
                "succeeded",
                true,
                true,
                null);
    }

    private static AdminOrderDetailResponse sampleDetail(String status, boolean cancellable, boolean refundable) {
        Instant created = Instant.parse("2026-08-16T12:00:00Z");
        return new AdminOrderDetailResponse(
                BigInteger.valueOf(42),
                status,
                List.of(new OrderItemResponse(
                        BigInteger.TEN, "Mug", 2, new BigDecimal("9.50"), new BigDecimal("19.00"))),
                new BigDecimal("19.00"),
                new BigDecimal("4.90"),
                new BigDecimal("23.90"),
                new ShippingAddressResponse("Narva mnt 1", "Tallinn", null, "10117", "EE"),
                "stripe",
                "succeeded",
                created,
                List.of(new OrderStatusUpdateResponse("pending", created)),
                cancellable,
                refundable,
                "EE123",
                "1-3 days",
                "shopper@example.test",
                "Ada",
                "Shopper",
                "555",
                false);
    }
}
