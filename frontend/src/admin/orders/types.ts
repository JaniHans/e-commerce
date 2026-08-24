/**
 * Admin customer-order API types. Separate from shopper /orders payloads.
 */
import type { ErrorResponse } from "../../auth/types.ts";
import type { OrderLine, OrderStatusUpdate, ShippingAddress } from "../../checkout/types.ts";
import { ORDER_STATUS_VALUES, type OrderStatus } from "../../order/types.ts";

export type { OrderStatus };

export type AdminOrderSummary = {
    id: string;
    status: string;
    createdAt: string;
    total: number;
    customerEmail: string;
    customerName: string;
    guest: boolean;
    paymentStatus: string;
    cancellable: boolean;
    refundable: boolean;
    trackingNumber?: string | null;
};

export type AdminOrderListResponse = {
    items: AdminOrderSummary[];
    page: number;
    size: number;
    totalItems: number;
    totalPages: number;
};

export type AdminOrderDetail = {
    id: string;
    status: string;
    items: OrderLine[];
    subtotal: number;
    shippingAmount: number;
    total: number;
    shippingAddress: ShippingAddress;
    paymentMethod: string;
    paymentStatus: string;
    createdAt: string;
    statusUpdates: OrderStatusUpdate[];
    cancellable: boolean;
    refundable: boolean;
    trackingNumber?: string | null;
    customerEmail: string;
    customerFirstName: string;
    customerLastName: string;
    customerPhone: string;
    guest: boolean;
};

export type AdminOrderListParams = {
    status?: OrderStatus | "";
    from?: string;
    to?: string;
    page?: number;
    size?: number;
};

export type AdminOrderListResult = AdminOrderListResponse | ErrorResponse;
export type AdminOrderResult = AdminOrderDetail | ErrorResponse;

export const ADMIN_ORDER_STATUS_VALUES = ORDER_STATUS_VALUES;

/**
 * Type guard for admin order API errors.
 */
export function isAdminOrderError(
    result: AdminOrderListResult | AdminOrderResult | { success: true } | ErrorResponse,
): result is ErrorResponse {
    return (
        typeof result === "object" &&
        result !== null &&
        "kind" in result &&
        (result as { kind?: string }).kind === "error"
    );
}
