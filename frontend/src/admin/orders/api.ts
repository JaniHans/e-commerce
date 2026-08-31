/**
 * ADMIN customer-order API client (JWT with ADMIN authority required).
 */
import axios, { type AxiosResponse } from "axios";
import { httpClient } from "../../axios/httpClient.ts";
import type { ErrorResponse } from "../../auth/types.ts";
import { checkoutIdString, type OrderLine } from "../../checkout/types.ts";
import type {
    AdminOrderDetail,
    AdminOrderListParams,
    AdminOrderListResponse,
    AdminOrderListResult,
    AdminOrderResult,
    AdminOrderSummary,
} from "./types.ts";

const MAX_PAGE_SIZE = 50;

function bearer(accessToken: string): { headers: { Authorization: string } } {
    return { headers: { Authorization: `Bearer ${accessToken}` } };
}

function toQueryParams(params: AdminOrderListParams = {}): Record<string, string | number> {
    const query: Record<string, string | number> = {};
    if (params.status) {
        query.status = params.status;
    }
    if (params.from) {
        query.from = params.from;
    }
    if (params.to) {
        query.to = params.to;
    }
    if (params.page !== undefined) {
        query.page = Math.max(0, params.page);
    }
    if (params.size !== undefined) {
        query.size = Math.min(MAX_PAGE_SIZE, Math.max(1, params.size));
    }
    return query;
}

function normalizeSummary(raw: AdminOrderSummary): AdminOrderSummary {
    return {
        ...raw,
        id: checkoutIdString(raw.id),
        total: Number(raw.total),
        guest: Boolean(raw.guest),
        cancellable: Boolean(raw.cancellable),
        refundable: Boolean(raw.refundable),
        trackingNumber: raw.trackingNumber ?? null,
    };
}

function normalizeDetail(raw: AdminOrderDetail): AdminOrderDetail {
    return {
        ...raw,
        id: checkoutIdString(raw.id),
        subtotal: Number(raw.subtotal),
        shippingAmount: Number(raw.shippingAmount),
        total: Number(raw.total),
        items: (raw.items ?? []).map((item: OrderLine) => ({
            ...item,
            productId: checkoutIdString(item.productId),
            unitPrice: Number(item.unitPrice),
            lineTotal: Number(item.lineTotal),
        })),
        statusUpdates: raw.statusUpdates ?? [],
        cancellable: Boolean(raw.cancellable),
        refundable: Boolean(raw.refundable),
        trackingNumber: raw.trackingNumber ?? null,
        deliveryWindow: raw.deliveryWindow ?? null,
        guest: Boolean(raw.guest),
    };
}

class AdminOrderApi {
    private async handleResponse<TResponse, TResult>(
        call: Promise<AxiosResponse<TResponse>>,
        onSuccess: (data: TResponse) => TResult,
        fallbackTitle: string,
    ): Promise<TResult | ErrorResponse> {
        try {
            const { data } = await call;
            return onSuccess(data);
        } catch (error) {
            return this.toErrorResponse(error, fallbackTitle);
        }
    }

    private toErrorResponse(error: unknown, fallbackTitle: string): ErrorResponse {
        if (axios.isAxiosError(error) && error.response) {
            const problem = error.response.data as {
                title?: string;
                detail?: string;
                code?: string;
            };
            const problemCode = typeof problem?.code === "string" ? problem.code : undefined;
            return {
                success: false,
                code: error.response.status,
                title: problem?.title ?? fallbackTitle,
                message: problem?.detail || "The server could not process the request",
                kind: "error",
                problemCode,
            };
        }
        return {
            success: false,
            code: 0,
            title: fallbackTitle,
            message: "Network error — please try again",
            kind: "error",
        };
    }

    /**
     * Lists every customer and guest order. Default sort is unprocessed first.
     */
    async listOrders(accessToken: string, params: AdminOrderListParams = {}): Promise<AdminOrderListResult> {
        return this.handleResponse(
            httpClient.get<AdminOrderListResponse>("/admin/orders", {
                ...bearer(accessToken),
                params: toQueryParams(params),
            }),
            (raw) => ({
                items: (raw.items ?? []).map(normalizeSummary),
                page: Number(raw.page),
                size: Number(raw.size),
                totalItems: Number(raw.totalItems),
                totalPages: Number(raw.totalPages),
            }),
            "Could not load orders",
        );
    }

    /**
     * Loads one customer order for fulfilment.
     */
    async getOrder(accessToken: string, orderId: string): Promise<AdminOrderResult> {
        return this.handleResponse(
            httpClient.get<AdminOrderDetail>(`/admin/orders/${orderId}`, bearer(accessToken)),
            normalizeDetail,
            "Could not load order",
        );
    }

    /**
     * Updates fulfilment status (ship / deliver) or cancels a pending order.
     */
    async patchOrder(
        accessToken: string,
        orderId: string,
        body: { status: string; trackingNumber?: string; deliveryWindow?: string },
    ): Promise<AdminOrderResult> {
        return this.handleResponse(
            httpClient.patch<AdminOrderDetail>(`/admin/orders/${orderId}`, body, bearer(accessToken)),
            normalizeDetail,
            "Could not update order",
        );
    }

    /**
     * Refunds a paid unprocessed order.
     */
    async refundOrder(accessToken: string, orderId: string): Promise<AdminOrderResult> {
        return this.handleResponse(
            httpClient.post<AdminOrderDetail>(`/admin/orders/${orderId}/refund`, {}, bearer(accessToken)),
            normalizeDetail,
            "Could not refund order",
        );
    }
}

export const adminOrderApi = new AdminOrderApi();
