/**
 * Reads the signed-in shopper's own review of one product.
 *
 * The public list is paged, so the reader's own review may not be on the page in view.
 * This hook asks for it directly, which is what gives the comment form a review id to
 * write to and the existing text to prefill.
 */
import { useCallback, useEffect, useState } from "react";
import { useAuth } from "../context/useAuth.ts";
import { reviewApi } from "./api.ts";
import { isReviewError, type ReviewResponse } from "./types.ts";

/** The answer plus the account and product it belongs to, so it expires by comparison. */
type LoadedReview = {
    key: string;
    review: ReviewResponse | null;
};

export type UseMyReviewResult = {
    /** The shopper's review, or `null` when they have none (or are not signed in). */
    myReview: ReviewResponse | null;
    /** Stores a review the page just created or updated, avoiding a refetch. */
    applyReview: (review: ReviewResponse) => void;
};

/**
 * @param productId product being viewed, or `undefined` while the route resolves
 */
export function useMyReview(productId: string | undefined): UseMyReviewResult {
    const { authenticatedSession } = useAuth();
    const accessToken = authenticatedSession?.accessToken;

    const key = accessToken && productId ? `${accessToken}|${productId}` : null;
    const [loaded, setLoaded] = useState<LoadedReview | null>(null);

    // Deriving the answer from the key means signing out or switching product drops the
    // previous account's review without an extra state write.
    const myReview = key !== null && loaded?.key === key ? loaded.review : null;

    useEffect(() => {
        if (!accessToken || !productId || key === null) {
            return;
        }

        let cancelled = false;

        async function load(token: string, id: string, cacheKey: string): Promise<void> {
            const result = await reviewApi.getMyReview(token, id);
            if (cancelled) {
                return;
            }
            // A failed lookup must not hide the rating control: fall back to "no review yet"
            // and let the server decide on submit.
            setLoaded({
                key: cacheKey,
                review: result === null || isReviewError(result) ? null : result,
            });
        }

        void load(accessToken, productId, key);
        return () => {
            cancelled = true;
        };
    }, [accessToken, productId, key]);

    const applyReview = useCallback((review: ReviewResponse) => {
        if (key === null) {
            return;
        }
        setLoaded({ key, review });
    }, [key]);

    return { myReview, applyReview };
}
