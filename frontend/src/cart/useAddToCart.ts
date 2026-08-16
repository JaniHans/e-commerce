/**
 * Adds one unit of a product to the current guest or authenticated cart.
 *
 * Callers stay on the current page. Success is a short `added` flag so catalog
 * cards and the product detail page share the same feedback without navigating.
 */
import { useCallback, useState } from "react";
import { useAuth } from "../context/useAuth.ts";
import { cartApi } from "./api.ts";
import { isCartError } from "./types.ts";

const ADD_QUANTITY = 1;

export type UseAddToCartResult = {
    adding: boolean;
    errorMessage: string | null;
    added: boolean;
    buttonLabel: string;
    addToCart: (productId: string) => Promise<void>;
};

/**
 * Posts quantity 1 to POST /api/cart/items without navigating to /cart.
 *
 * Guests send the HttpOnly cart cookie via the shared axios client; signed-in
 * callers attach the in-memory access token.
 *
 * @returns Adding, error, and added state plus the addToCart action.
 */
export function useAddToCart(): UseAddToCartResult {
    const { authenticatedSession } = useAuth();
    const accessToken = authenticatedSession?.accessToken;

    const [adding, setAdding] = useState(false);
    const [errorMessage, setErrorMessage] = useState<string | null>(null);
    const [added, setAdded] = useState(false);

    const addToCart = useCallback(async (productId: string): Promise<void> => {
        setAdding(true);
        setErrorMessage(null);
        setAdded(false);
        const result = await cartApi.addItem(
            { productId, quantity: ADD_QUANTITY },
            accessToken,
        );
        setAdding(false);
        if (isCartError(result)) {
            setErrorMessage(result.message);
            return;
        }
        setAdded(true);
    }, [accessToken]);

    const buttonLabel = adding ? "Adding…" : added ? "Added" : "Add to cart";

    return { adding, errorMessage, added, buttonLabel, addToCart };
}
