package backend.dto.order;

import backend.dto.checkout.OrderResponse;

import java.util.List;

/**
 * Paginated JWT order history. Field names match OpenAPI {@code OrderListResponse}.
 *
 * @param items      orders on this page
 * @param page       zero-based page index
 * @param size       page size after clamp
 * @param totalItems total matching orders
 * @param totalPages total pages
 */
public record OrderListResponse(
        List<OrderResponse> items,
        int page,
        int size,
        long totalItems,
        int totalPages
) {
}
