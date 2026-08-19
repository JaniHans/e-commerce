/**
 * Checkout API client (optional JWT + guest cart cookie via axios).
 */
import axios, { type AxiosResponse } from "axios";
import { httpClient } from "../axios/httpClient.ts";
import type { ErrorResponse } from "../auth/types.ts";
import { cartIdString } from "../cart/types.ts";
import type {
    CheckoutRequest,
    CheckoutSession,
    CheckoutSessionResult,
    CheckoutOrderResult,
    Order,
    OrderLine,
} from "./types.ts";
import { checkoutIdString } from "./types.ts";
import { paymentErrorMessage } from "./paymentErrors.ts";

function optionalBearer(accessToken?: string): { headers?: { Authorization: string } } {
    if (!accessToken) {
        return {};
    }
    return { headers: { Authorization: `Bearer ${accessToken}` } };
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
    };
}

function normalizeSession(raw: CheckoutSession): CheckoutSession {
    return {
        ...raw,
        cart: {
            id: cartIdString(raw.cart.id),
            subtotal: Number(raw.cart.subtotal),
            items: (raw.cart.items ?? []).map((item) => ({
                ...item,
                id: cartIdString(item.id),
                productId: cartIdString(item.productId),
                unitPrice: Number(item.unitPrice),
                lineTotal: Number(item.lineTotal),
            })),
        },
        shippingMethods: (raw.shippingMethods ?? []).map((method) => ({
            ...method,
            amount: Number(method.amount),
        })),
        allowedCountries: raw.allowedCountries ?? [],
        prefill: raw.prefill,
        paymentCurrency: raw.paymentCurrency,
    };
}

class CheckoutApi {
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
                errors?: Record<string, string>;
                code?: string;
            };
            const fieldMessages = problem?.errors ? Object.values(problem.errors).join(" ") : "";
            const problemCode = typeof problem?.code === "string" ? problem.code : undefined;
            const mappedPayment = problemCode
                ? paymentErrorMessage(null, problemCode, problem?.detail)
                : "";
            return {
                success: false,
                code: error.response.status,
                title: problem?.title ?? fallbackTitle,
                message: fieldMessages || mappedPayment || problem?.detail || "The server could not process the request",
                kind: "error",
                errors: problem?.errors,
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
     * Loads cart, shipping methods, and prefill. Does not create an order.
     */
    async getSession(accessToken?: string): Promise<CheckoutSessionResult> {
        return this.handleResponse(
            httpClient.get<CheckoutSession>("/checkout", optionalBearer(accessToken)),
            (data) => normalizeSession(data),
            "Could not load checkout",
        );
    }

    /**
     * Places a pending order and returns a Stripe PaymentIntent client secret.
     */
    async placeOrder(body: CheckoutRequest, accessToken?: string): Promise<CheckoutOrderResult> {
        return this.handleResponse(
            httpClient.post<Order>("/checkout", body, optionalBearer(accessToken)),
            (data) => normalizeOrder(data),
            "Could not place order",
        );
    }

    /**
     * Confirms payment after Stripe.js {@code confirmPayment} by retrieving the PaymentIntent server-side.
     */
    async confirmPayment(orderId: string, accessToken?: string): Promise<CheckoutOrderResult> {
        return this.handleResponse(
            httpClient.post<Order>(`/checkout/${orderId}/payments/confirm`, {}, optionalBearer(accessToken)),
            (data) => normalizeOrder(data),
            "Could not confirm payment",
        );
    }
}

export const checkoutApi = new CheckoutApi();
