/**
 * Authenticated order history API client (JWT required).
 *
 * Matches GET /api/orders, GET /api/orders/{id}, POST /api/orders/{id}/cancel.
 */
import axios, { type AxiosResponse } from "axios";
import { httpClient } from "../axios/httpClient.ts";
import type { ErrorResponse } from "../auth/types.ts";
import { checkoutIdString, type Order, type OrderLine } from "../checkout/types.ts";
import type { OrderListParams, OrderListResponse, OrderListResult, OrderResult } from "./types.ts";

const MAX_PAGE_SIZE = 50;

function bearer(accessToken: string): { headers: { Authorization: string } } {
    return { headers: { Authorization: `Bearer ${accessToken}` } };
}

function toQueryParams(params: OrderListParams = {}): Record<string, string | number> {
    const query: Record<string, string | number> = {};
    if (params.status) {
        query.status = params.status;
    }
    if (params.sort) {
        query.sort = params.sort;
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

function normalizeOrder(raw: Order): Order {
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
        trackingNumber: raw.trackingNumber ?? null,
        estimatedDeliveryDaysMin:
            raw.estimatedDeliveryDaysMin == null ? null : Number(raw.estimatedDeliveryDaysMin),
        estimatedDeliveryDaysMax:
            raw.estimatedDeliveryDaysMax == null ? null : Number(raw.estimatedDeliveryDaysMax),
    };
}

function normalizeList(raw: OrderListResponse): OrderListResponse {
    return {
        items: (raw.items ?? []).map(normalizeOrder),
        page: Number(raw.page),
        size: Number(raw.size),
        totalItems: Number(raw.totalItems),
        totalPages: Number(raw.totalPages),
    };
}

class OrderApi {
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
     * Lists the authenticated user's orders.
     */
    async listOrders(accessToken: string, params: OrderListParams = {}): Promise<OrderListResult> {
        return this.handleResponse(
            httpClient.get<OrderListResponse>("/orders", {
                ...bearer(accessToken),
                params: toQueryParams(params),
            }),
            normalizeList,
            "Could not load orders",
        );
    }

    /**
     * Loads one owned order. Foreign or missing ids are returned as 404 errors.
     */
    async getOrder(accessToken: string, orderId: string): Promise<OrderResult> {
        return this.handleResponse(
            httpClient.get<Order>(`/orders/${orderId}`, bearer(accessToken)),
            normalizeOrder,
            "Could not load order",
        );
    }

    /**
     * Cancels a pending order owned by the current user.
     */
    async cancelOrder(accessToken: string, orderId: string): Promise<OrderResult> {
        return this.handleResponse(
            httpClient.post<Order>(`/orders/${orderId}/cancel`, {}, bearer(accessToken)),
            normalizeOrder,
            "Could not cancel order",
        );
    }
}

export const orderApi = new OrderApi();
