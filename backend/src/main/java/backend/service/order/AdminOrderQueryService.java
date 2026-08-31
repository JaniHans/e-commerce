package backend.service.order;

import backend.dto.checkout.OrderResponse;
import backend.dto.order.AdminOrderDetailResponse;
import backend.dto.order.AdminOrderListResponse;
import backend.dto.order.AdminOrderSummaryResponse;
import backend.entity.Order;
import backend.entity.OrderCustomerDetails;
import backend.entity.OrderStatusEvent;
import backend.exception.ResourceNotFoundException;
import backend.repository.OrderRepository;
import backend.repository.OrderStatusEventRepository;
import backend.service.checkout.CheckoutOrderFactory;
import backend.service.checkout.CheckoutOrderMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.time.Instant;
import java.util.List;

/**
 * Admin list/detail of every customer and guest order.
 */
@Service
public class AdminOrderQueryService {

    private static final int MAX_PAGE_SIZE = 50;

    private final OrderRepository orderRepository;
    private final OrderStatusEventRepository orderStatusEventRepository;

    public AdminOrderQueryService(
            OrderRepository orderRepository,
            OrderStatusEventRepository orderStatusEventRepository) {
        this.orderRepository = orderRepository;
        this.orderStatusEventRepository = orderStatusEventRepository;
    }

    /**
     * Lists all orders with unprocessed ({@code pending}, {@code paid}) first.
     *
     * @param status optional status filter
     * @param from   inclusive created-at start
     * @param to     inclusive created-at end
     * @param page   zero-based page
     * @param size   requested page size
     * @return paginated admin summaries
     */
    @Transactional(readOnly = true)
    public AdminOrderListResponse list(String status, Instant from, Instant to, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Specification<Order> spec = OrderRepository.hasStatus(status)
                .and(OrderRepository.createdFrom(from))
                .and(OrderRepository.createdTo(to))
                .and(OrderRepository.unprocessedFirst());
        Page<Order> result = orderRepository.findAllWithAdminGraph(spec, PageRequest.of(safePage, safeSize));
        List<AdminOrderSummaryResponse> items = result.getContent().stream()
                .map(AdminOrderQueryService::toSummary)
                .toList();
        return new AdminOrderListResponse(
                items,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages());
    }

    /**
     * @param orderId path id
     * @return full admin payload including decrypted contact
     */
    @Transactional(readOnly = true)
    public AdminOrderDetailResponse get(BigInteger orderId) {
        Order order = orderRepository.findWithDetailGraphById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        List<OrderStatusEvent> events = orderStatusEventRepository.findByOrder_IdOrderByOccurredAtAscIdAsc(orderId);
        return toDetail(order, events);
    }

    private static AdminOrderSummaryResponse toSummary(Order order) {
        OrderResponse mapped = CheckoutOrderMapper.toResponse(order, List.of());
        OrderCustomerDetails details = order.getCustomerDetails();
        String email = details == null ? "" : nullToEmpty(details.getEmail());
        String name = details == null
                ? ""
                : (nullToEmpty(details.getFirstName()) + " " + nullToEmpty(details.getLastName())).trim();
        return new AdminOrderSummaryResponse(
                order.getId(),
                order.getStatus(),
                order.getCreatedAt(),
                mapped.total(),
                email,
                name,
                order.getUser() == null,
                mapped.paymentStatus(),
                CheckoutOrderMapper.isCancellable(order.getStatus()),
                CheckoutOrderFactory.ORDER_PAID.equals(order.getStatus()),
                blankToNull(order.getTrackingNumber())
        );
    }

    static AdminOrderDetailResponse toDetail(Order order, List<OrderStatusEvent> events) {
        OrderResponse mapped = CheckoutOrderMapper.toResponse(order, events);
        OrderCustomerDetails details = order.getCustomerDetails();
        return new AdminOrderDetailResponse(
                mapped.id(),
                mapped.status(),
                mapped.items() == null ? List.of() : mapped.items(),
                mapped.subtotal(),
                mapped.shippingAmount(),
                mapped.total(),
                mapped.shippingAddress(),
                mapped.paymentMethod(),
                mapped.paymentStatus(),
                mapped.createdAt(),
                mapped.statusUpdates(),
                mapped.cancellable(),
                CheckoutOrderFactory.ORDER_PAID.equals(order.getStatus()),
                mapped.trackingNumber(),
                blankToNull(order.getEstimatedDeliveryWindow()),
                details == null ? "" : nullToEmpty(details.getEmail()),
                details == null ? "" : nullToEmpty(details.getFirstName()),
                details == null ? "" : nullToEmpty(details.getLastName()),
                details == null ? "" : nullToEmpty(details.getPhone()),
                order.getUser() == null
        );
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value;
    }
}
