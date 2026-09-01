/**
 * Checkout API types aligned with docs/api/openapi.yaml.
 */
import type { ErrorResponse } from "../auth/types.ts";
import type { Cart } from "../cart/types.ts";

export type ShippingAddress = {
    street: string;
    city: string;
    state?: string | null;
    postalCode: string;
    country: string;
};

export type ShippingMethod = {
    code: string;
    label: string;
    amount: number;
};

export type CheckoutPrefill = {
    email: string;
    firstName: string;
    lastName: string;
    phone: string;
    shippingAddress: ShippingAddress;
};

export type CheckoutSession = {
    cart: Cart;
    shippingMethods: ShippingMethod[];
    allowedCountries: string[];
    prefill: CheckoutPrefill;
    paymentCurrency: string;
};

export type CheckoutRequest = {
    email: string;
    firstName: string;
    lastName: string;
    phone: string;
    shippingAddress: ShippingAddress;
    shippingMethod: string;
    paymentMethod: "card";
};

export type OrderLine = {
    productId: string;
    productName: string;
    quantity: number;
    unitPrice: number;
    lineTotal: number;
};

export type OrderStatusUpdate = {
    status: string;
    occurredAt: string;
};

export type Order = {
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
    paymentClientSecret?: string | null;
    statusUpdates?: readonly OrderStatusUpdate[];
    cancellable?: boolean;
    trackingNumber?: string | null;
    estimatedDeliveryDaysMin?: number | null;
    estimatedDeliveryDaysMax?: number | null;
};

export type CheckoutSessionResult = CheckoutSession | ErrorResponse;
export type CheckoutOrderResult = Order | ErrorResponse;

/**
 * Type guard for checkout API error results.
 */
export function isCheckoutError(
    result: CheckoutSessionResult | CheckoutOrderResult,
): result is ErrorResponse {
    return (
        typeof result === "object" &&
        result !== null &&
        "kind" in result &&
        (result as { kind?: string }).kind === "error"
    );
}

/**
 * Normalizes numeric ids from JSON number or string.
 */
export function checkoutIdString(id: string | number): string {
    return String(id);
}
