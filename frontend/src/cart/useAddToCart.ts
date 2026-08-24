/**
 * Adds one unit of a product to the current guest or authenticated cart.
 *
 * Callers stay on the current page. After a successful add the button shows
 * "Added" for 2000 ms, then returns to "Add to cart".
 */
import { useCallback, useEffect, useRef, useState } from "react";
import { useAuth } from "../context/useAuth.ts";
import { cartApi } from "./api.ts";
import { notifyCartUpdated } from "./cartEvents.ts";
import { isCartError } from "./types.ts";

const ADD_QUANTITY = 1;
const ADDED_LABEL_MS = 2000;

export type UseAddToCartResult = {
    adding: boolean;
    errorMessage: string | null;
    added: boolean;
    buttonLabel: string;
    addToCart: (productId: string) => Promise<void>;
};

/**
 * Clears a pending "Added" label timer if one is running.
 */
function clearAddedTimer(timerRef: { current: number | null }): void {
    if (timerRef.current !== null) {
        window.clearTimeout(timerRef.current);
        timerRef.current = null;
    }
}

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
    const addedTimerRef = useRef<number | null>(null);

    useEffect(() => {
        return () => clearAddedTimer(addedTimerRef);
    }, []);

    const addToCart = useCallback(async (productId: string): Promise<void> => {
        clearAddedTimer(addedTimerRef);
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
        notifyCartUpdated();
        addedTimerRef.current = window.setTimeout(() => {
            setAdded(false);
            addedTimerRef.current = null;
        }, ADDED_LABEL_MS);
    }, [accessToken]);

    const buttonLabel = adding ? "Adding…" : added ? "Added" : "Add to cart";

    return { adding, errorMessage, added, buttonLabel, addToCart };
}
