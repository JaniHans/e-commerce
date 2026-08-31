/**
 * Resolves review eligibility for a list of products in one request.
 *
 * Keeping this in a hook means a catalog page asks once per page instead of once per card,
 * which is what stops the rating guard from turning into an N+1 request storm.
 */
import { useEffect, useState } from "react";
import { useAuth } from "../context/useAuth.ts";
import { reviewApi } from "./api.ts";
import { isReviewError, type ReviewEligibility } from "./types.ts";

export type ReviewEligibilityMap = ReadonlyMap<string, ReviewEligibility>;

const EMPTY: ReviewEligibilityMap = new Map();

/**
 * @param productIds products currently rendered; anonymous visitors skip the request
 * @returns eligibility by product id, empty until the answer arrives
 */
export function useReviewEligibility(productIds: readonly string[]): ReviewEligibilityMap {
    const { authenticatedSession } = useAuth();
    const accessToken = authenticatedSession?.accessToken;
    const idsKey = productIds.join(",");

    const skip = !accessToken || idsKey.length === 0;
    const [eligibility, setEligibility] = useState<ReviewEligibilityMap>(EMPTY);

    useEffect(() => {
        if (!accessToken || idsKey.length === 0) {
            return;
        }

        let cancelled = false;

        async function load(token: string): Promise<void> {
            const result = await reviewApi.getEligibility(token, idsKey.split(","));
            if (cancelled) {
                return;
            }
            if (isReviewError(result)) {
                // A failed lookup must not lock the control: fall back to letting the
                // server decide on submit.
                setEligibility(EMPTY);
                return;
            }
            setEligibility(new Map(result.items.map((item) => [item.productId, item])));
        }

        void load(accessToken);
        return () => {
            cancelled = true;
        };
    }, [accessToken, idsKey]);

    return skip ? EMPTY : eligibility;
}
