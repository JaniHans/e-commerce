/**
 * Browser event used to refresh the NavBar cart badge after cart mutations.
 */
export const CART_UPDATED_EVENT = "cart-updated";

export function notifyCartUpdated(): void {
    window.dispatchEvent(new Event(CART_UPDATED_EVENT));
}
