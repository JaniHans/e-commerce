package backend.dto.order;

import java.util.List;

/**
 * Paginated admin order list. Field names match the customer list contract.
 */
public record AdminOrderListResponse(
        List<AdminOrderSummaryResponse> items,
        int page,
        int size,
        long totalItems,
        int totalPages
) {
}
