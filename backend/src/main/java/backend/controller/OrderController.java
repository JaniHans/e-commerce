package backend.controller;

import backend.dto.checkout.OrderResponse;
import backend.dto.order.OrderListResponse;
import backend.enums.OrderSort;
import backend.enums.OrderStatusFilter;
import backend.service.order.OrderCancellationService;
import backend.service.order.OrderInstantRange;
import backend.service.order.OrderQueryService;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigInteger;
import java.util.UUID;

/**
 * Authenticated order history, detail, and cancel/refund for unprocessed orders.
 * <p>
 * Responses are not stored in shared caches. Wrong owner is 404.
 * </p>
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderQueryService orderQueryService;
    private final OrderCancellationService orderCancellationService;

    public OrderController(
            OrderQueryService orderQueryService,
            OrderCancellationService orderCancellationService) {
        this.orderQueryService = orderQueryService;
        this.orderCancellationService = orderCancellationService;
    }

    @GetMapping
    public ResponseEntity<OrderListResponse> listOrders(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) String status,
            @RequestParam(required = false, defaultValue = "date_desc") String sort,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        OrderListResponse body = orderQueryService.list(
                currentUserId(jwt),
                OrderStatusFilter.fromQuery(status),
                OrderSort.fromQuery(sort),
                OrderInstantRange.parseFrom(from),
                OrderInstantRange.parseTo(to),
                page,
                size);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(body);
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<OrderResponse> getOrder(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable BigInteger orderId) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(orderQueryService.get(currentUserId(jwt), orderId));
    }

    @PostMapping("/{orderId}/cancel")
    public ResponseEntity<OrderResponse> cancelOrder(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable BigInteger orderId) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(orderCancellationService.cancel(currentUserId(jwt), orderId));
    }

    private static UUID currentUserId(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null || jwt.getSubject().isBlank()) {
            throw new BadCredentialsException("Unauthorized access");
        }
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException ex) {
            throw new BadCredentialsException("Unauthorized access");
        }
    }
}
