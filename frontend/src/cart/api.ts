/**
 * Shopping cart API client.
 *
 * Uses the shared axios httpClient (`withCredentials`) so guest HttpOnly cookies
 * are sent automatically. Optional Bearer token is used for persistent carts.
 */
import axios, { type AxiosResponse } from "axios";
import { httpClient } from "../axios/httpClient.ts";
import type { ErrorResponse } from "../auth/types.ts";
import type {
    AddCartItemRequest,
    Cart,
    CartDeleteResult,
    CartItem,
    CartResult,
    UpdateCartItemRequest,
} from "./types.ts";
import { cartIdString } from "./types.ts";

/**
 * Builds an Authorization header when an access token is available.
 */
function optionalBearer(accessToken?: string): { headers?: { Authorization: string } } {
    if (!accessToken) {
        return {};
    }
    return { headers: { Authorization: `Bearer ${accessToken}` } };
}

/**
 * Maps API cart payloads so numeric ids are always strings for the UI.
 */
export function normalizeCart(raw: Cart): Cart {
    return {
        id: cartIdString(raw.id),
        subtotal: Number(raw.subtotal),
        items: (raw.items ?? []).map((item: CartItem) => ({
            id: cartIdString(item.id),
            productId: item.productId != null ? cartIdString(item.productId) : "",
            productName: item.productName,
            quantity: item.quantity,
            unitPrice: Number(item.unitPrice),
            lineTotal: Number(item.lineTotal),
            imageUrl: item.imageUrl ?? null,
            imageVariants: item.imageVariants ?? {},
        })),
        warnings: raw.warnings ?? [],
        recommendations: (raw.recommendations ?? []).map((item) => ({
            productId: cartIdString(item.productId),
            name: item.name,
            price: Number(item.price),
            imageUrl: item.imageUrl ?? null,
            imageVariants: item.imageVariants ?? {},
        })),
    };
}

/**
 * Type-safe client for cart endpoints documented in docs/api/openapi.yaml.
 */
class CartApi {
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
            const problem = error.response.data as { title?: string; detail?: string };
            return {
                success: false,
                code: error.response.status,
                title: problem?.title ?? fallbackTitle,
                message: problem?.detail ?? "The server could not process the request",
                kind: "error",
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
     * Loads the current guest or authenticated cart.
     */
    async getCart(accessToken?: string): Promise<CartResult> {
        return this.handleResponse(
            httpClient.get<Cart>("/cart", optionalBearer(accessToken)),
            (data) => normalizeCart(data),
            "Could not load cart",
        );
    }

    /**
     * Adds a product to the cart (or increases quantity).
     */
    async addItem(body: AddCartItemRequest, accessToken?: string): Promise<CartResult> {
        return this.handleResponse(
            httpClient.post<Cart>("/cart/items", body, optionalBearer(accessToken)),
            (data) => normalizeCart(data),
            "Could not add item to cart",
        );
    }

    /**
     * Updates quantity for one cart line.
     */
    async updateItemQuantity(
        cartItemId: string | number,
        body: UpdateCartItemRequest,
        accessToken?: string,
    ): Promise<CartResult> {
        return this.handleResponse(
            httpClient.patch<Cart>(
                `/cart/items/${cartIdString(cartItemId)}`,
                body,
                optionalBearer(accessToken),
            ),
            (data) => normalizeCart(data),
            "Could not update cart item",
        );
    }

    /**
     * Removes one cart line.
     */
    async removeItem(cartItemId: string | number, accessToken?: string): Promise<CartDeleteResult> {
        return this.handleResponse(
            httpClient.delete(`/cart/items/${cartIdString(cartItemId)}`, optionalBearer(accessToken)),
            () => ({ success: true as const }),
            "Could not remove cart item",
        );
    }
}

export const cartApi = new CartApi();
