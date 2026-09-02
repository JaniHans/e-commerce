/**
 * Cart API types aligned with docs/api/openapi.yaml Cart schemas.
 */
import type { ErrorResponse } from "../auth/types.ts";

/**
 * One line in the shopping cart response.
 */
export type CartItem = {
    id: string;
    productId: string;
    productName: string;
    quantity: number;
    unitPrice: number;
    lineTotal: number;
    imageUrl?: string | null;
    imageVariants?: Record<string, string>;
};

export type CartRecommendation = {
    productId: string;
    name: string;
    price: number;
    imageUrl?: string | null;
    imageVariants?: Record<string, string>;
};

/**
 * Full cart payload returned by GET/POST/PATCH cart endpoints.
 */
export type Cart = {
    id: string;
    items: CartItem[];
    subtotal: number;
    warnings: string[];
    recommendations: CartRecommendation[];
};

/**
 * Body for POST /api/cart/items.
 */
export type AddCartItemRequest = {
    productId: string;
    quantity: number;
};

/**
 * Body for PATCH /api/cart/items/{cartItemId}.
 */
export type UpdateCartItemRequest = {
    quantity: number;
};

export type CartResult = Cart | ErrorResponse;
export type CartDeleteResult = { success: true } | ErrorResponse;

/**
 * Type guard for cart API error results.
 */
export function isCartError(result: CartResult | CartDeleteResult): result is ErrorResponse {
    return (
        typeof result === "object" &&
        result !== null &&
        "kind" in result &&
        (result as { kind?: string }).kind === "error"
    );
}

/**
 * Normalizes numeric cart/product ids from JSON number or string.
 */
export function cartIdString(id: string | number): string {
    return String(id);
}
