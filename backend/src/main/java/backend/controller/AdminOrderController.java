package backend.controller;

import backend.dto.order.AdminOrderDetailResponse;
import backend.dto.order.AdminOrderListResponse;
import backend.dto.order.AdminOrderPatchRequest;
import backend.enums.OrderStatusFilter;
import backend.service.order.AdminOrderCommandService;
import backend.service.order.AdminOrderQueryService;
import backend.service.order.OrderInstantRange;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigInteger;

/**
 * ADMIN-only customer order management. Paths sit under {@code /api/admin/**}.
 */
@RestController
@RequestMapping("/api/admin/orders")
public class AdminOrderController {

    private final AdminOrderQueryService adminOrderQueryService;
    private final AdminOrderCommandService adminOrderCommandService;

    public AdminOrderController(
            AdminOrderQueryService adminOrderQueryService,
            AdminOrderCommandService adminOrderCommandService) {
        this.adminOrderQueryService = adminOrderQueryService;
        this.adminOrderCommandService = adminOrderCommandService;
    }

    @GetMapping
    public ResponseEntity<AdminOrderListResponse> listOrders(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        AdminOrderListResponse body = adminOrderQueryService.list(
                OrderStatusFilter.fromQuery(status),
                OrderInstantRange.parseFrom(from),
                OrderInstantRange.parseTo(to),
                page,
                size);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(body);
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<AdminOrderDetailResponse> getOrder(@PathVariable BigInteger orderId) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(adminOrderQueryService.get(orderId));
    }

    @PatchMapping("/{orderId}")
    public ResponseEntity<AdminOrderDetailResponse> patchOrder(
            @PathVariable BigInteger orderId,
            @Valid @RequestBody AdminOrderPatchRequest request) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(adminOrderCommandService.patch(orderId, request));
    }

    @PostMapping("/{orderId}/refund")
    public ResponseEntity<AdminOrderDetailResponse> refundOrder(@PathVariable BigInteger orderId) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(adminOrderCommandService.refund(orderId));
    }
}
