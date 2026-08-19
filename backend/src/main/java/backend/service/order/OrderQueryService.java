package backend.service.order;

import backend.dto.checkout.OrderResponse;
import backend.dto.order.OrderListResponse;
import backend.entity.Order;
import backend.entity.User;
import backend.enums.OrderSort;
import backend.exception.ResourceNotFoundException;
import backend.repository.OrderRepository;
import backend.service.checkout.CheckoutOrderMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.util.List;
import java.util.UUID;

/**
 * JWT-scoped order list and detail. Guest orders are never returned.
 */
@Service
public class OrderQueryService {

    private static final int MAX_PAGE_SIZE = 50;

    private final OrderRepository orderRepository;

    public OrderQueryService(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    /**
     * Lists orders owned by {@code userId}, optionally filtered by status.
     *
     * @param userId JWT subject
     * @param status allow-listed status, or {@code null} for all
     * @param sort   allow-listed sort, or {@code null} for date descending
     * @param page   zero-based page
     * @param size   requested page size (clamped to 50)
     * @return page with OpenAPI {@code items}/{@code totalItems} names
     */
    @Transactional(readOnly = true)
    public OrderListResponse list(UUID userId, String status, OrderSort sort, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        OrderSort safeSort = sort != null ? sort : OrderSort.DATE_DESC;
        PageRequest pageable = PageRequest.of(safePage, safeSize, toSort(safeSort));
        Page<Order> result = status == null
                ? orderRepository.findByUser_Id(userId, pageable)
                : orderRepository.findByUser_IdAndStatus(userId, status, pageable);
        List<OrderResponse> items = result.getContent().stream()
                .map(CheckoutOrderMapper::toResponse)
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
        return CheckoutOrderMapper.toResponse(order);
    }

    static void requireOwner(Order order, UUID userId) {
        User owner = order.getUser();
        if (owner == null || owner.getId() == null || !userId.equals(owner.getId())) {
            throw new ResourceNotFoundException("Order not found");
        }
    }

    private static Sort toSort(OrderSort sort) {
        return switch (sort) {
            case DATE_ASC -> Sort.by(Sort.Direction.ASC, "createdAt");
            case STATUS_ASC -> Sort.by(Sort.Direction.ASC, "status");
            case STATUS_DESC -> Sort.by(Sort.Direction.DESC, "status");
            case DATE_DESC -> Sort.by(Sort.Direction.DESC, "createdAt");
        };
    }
}
