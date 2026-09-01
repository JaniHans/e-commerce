package backend.service.order;

import backend.dto.checkout.OrderResponse;
import backend.dto.delivery.DeliveryOptionResponse;
import backend.dto.order.OrderListResponse;
import backend.entity.Order;
import backend.entity.OrderStatusEvent;
import backend.entity.User;
import backend.enums.OrderSort;
import backend.exception.ResourceNotFoundException;
import backend.repository.OrderRepository;
import backend.repository.OrderStatusEventRepository;
import backend.service.checkout.CheckoutOrderMapper;
import backend.service.delivery.DeliveryOptionService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * JWT-scoped order list and detail. Guest orders are never returned.
 */
@Service
public class OrderQueryService {

    private static final int MAX_PAGE_SIZE = 50;

    private final OrderRepository orderRepository;
    private final OrderStatusEventRepository orderStatusEventRepository;
    private final DeliveryOptionService deliveryOptionService;

    public OrderQueryService(
            OrderRepository orderRepository,
            OrderStatusEventRepository orderStatusEventRepository,
            DeliveryOptionService deliveryOptionService) {
        this.orderRepository = orderRepository;
        this.orderStatusEventRepository = orderStatusEventRepository;
        this.deliveryOptionService = deliveryOptionService;
    }

    /**
     * Lists orders owned by {@code userId}, optionally filtered by status and created-at range.
     *
     * @param userId JWT subject
     * @param status allow-listed status, or {@code null} for all
     * @param sort   allow-listed sort, or {@code null} for date descending
     * @param from   inclusive created-at start, or {@code null}
     * @param to     inclusive created-at end, or {@code null}
     * @param page   zero-based page
     * @param size   requested page size (clamped to 50)
     * @return page with OpenAPI {@code items}/{@code totalItems} names
     */
    @Transactional(readOnly = true)
    public OrderListResponse list(
            UUID userId,
            String status,
            OrderSort sort,
            Instant from,
            Instant to,
            int page,
            int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        OrderSort safeSort = sort != null ? sort : OrderSort.DATE_DESC;
        PageRequest pageable = PageRequest.of(safePage, safeSize, toSort(safeSort));
        Specification<Order> spec = OrderRepository.ownedBy(userId)
                .and(OrderRepository.hasStatus(status))
                .and(OrderRepository.createdFrom(from))
                .and(OrderRepository.createdTo(to));
        Page<Order> result = orderRepository.findAll(spec, pageable);
        Map<BigInteger, List<OrderStatusEvent>> eventsByOrder = eventsByOrder(result.getContent());
        List<OrderResponse> items = result.getContent().stream()
                .map(order -> CheckoutOrderMapper.toResponse(
                        order, eventsByOrder.getOrDefault(order.getId(), List.of()), deliveryFor(order)))
                .toList();
        return new OrderListResponse(
                items,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages());
    }

    /**
     * Loads one order for the JWT user. Missing, guest, or foreign orders are 404.
     *
     * @param userId  JWT subject
     * @param orderId path id
     * @return public order payload without {@code paymentClientSecret}
     */
    @Transactional(readOnly = true)
    public OrderResponse get(UUID userId, BigInteger orderId) {
        Order order = orderRepository.findWithDetailGraphById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        requireOwner(order, userId);
        List<OrderStatusEvent> events = orderStatusEventRepository.findByOrder_IdOrderByOccurredAtAscIdAsc(orderId);
        return CheckoutOrderMapper.toResponse(order, events, deliveryFor(order));
    }

    static void requireOwner(Order order, UUID userId) {
        User owner = order.getUser();
        if (owner == null || owner.getId() == null || !userId.equals(owner.getId())) {
            throw new ResourceNotFoundException("Order not found");
        }
    }

    private Map<BigInteger, List<OrderStatusEvent>> eventsByOrder(List<Order> orders) {
        List<BigInteger> ids = orders.stream().map(Order::getId).toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return orderStatusEventRepository.findByOrder_IdInOrderByOccurredAtAscIdAsc(ids).stream()
                .collect(Collectors.groupingBy(event -> event.getOrder().getId()));
    }

    private static Sort toSort(OrderSort sort) {
        return switch (sort) {
            case DATE_ASC -> Sort.by(Sort.Direction.ASC, "createdAt");
            case STATUS_ASC -> Sort.by(Sort.Direction.ASC, "status");
            case STATUS_DESC -> Sort.by(Sort.Direction.DESC, "status");
            case DATE_DESC -> Sort.by(Sort.Direction.DESC, "createdAt");
        };
    }

    private DeliveryOptionResponse deliveryFor(Order order) {
        return deliveryOptionService.findIncludingInactive(order.getShippingMethod()).orElse(null);
    }
}
