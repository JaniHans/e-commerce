/**
 * Order history types aligned with docs/api/openapi.yaml Orders paths.
 */
import type { ErrorResponse } from "../auth/types.ts";
import type { Order } from "../checkout/types.ts";

export type { Order, OrderLine, OrderStatusUpdate } from "../checkout/types.ts";

export const ORDER_STATUS_VALUES = [
    "pending",
    "paid",
    "shipped",
    "delivered",
    "cancelled",
] as const;

export type OrderStatus = (typeof ORDER_STATUS_VALUES)[number];

export const ORDER_SORT_VALUES = [
    "date_desc",
    "date_asc",
    "status_asc",
    "status_desc",
] as const;

export type OrderSort = (typeof ORDER_SORT_VALUES)[number];

export const DEFAULT_ORDER_SORT: OrderSort = "date_desc";

export type OrderListResponse = {
    items: Order[];
    page: number;
    size: number;
    totalItems: number;
    totalPages: number;
};

export type OrderListParams = {
    status?: OrderStatus | "";
    sort?: OrderSort;
    from?: string;
    to?: string;
    page?: number;
    size?: number;
};

export type OrderListResult = OrderListResponse | ErrorResponse;
export type OrderResult = Order | ErrorResponse;

/**
 * Type guard for order API error results.
 */
export function isOrderError(result: OrderListResult | OrderResult): result is ErrorResponse {
    return (
        typeof result === "object" &&
        result !== null &&
        "kind" in result &&
        (result as { kind?: string }).kind === "error"
    );
}

/**
 * True when the status string is an allow-listed filter value.
 */
export function isOrderStatus(value: string): value is OrderStatus {
    return (ORDER_STATUS_VALUES as readonly string[]).includes(value);
}

/**
 * True when the sort string is an allow-listed value.
 */
export function isOrderSort(value: string): value is OrderSort {
    return (ORDER_SORT_VALUES as readonly string[]).includes(value);
}
