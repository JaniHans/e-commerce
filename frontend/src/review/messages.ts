/**
 * Shopper-facing wording for review rules.
 *
 * Shared so the catalog card and the product page explain a blocked rating control the
 * same way the server would explain the rejected request.
 */
import type { ReviewEligibilityReason } from "./types.ts";

export const NOT_PURCHASED_MESSAGE = "Only verified buyers can rate this product";
export const ALREADY_REVIEWED_MESSAGE = "You have already rated this product";
export const RATE_BEFORE_COMMENT_MESSAGE =
    "Give this product a rating first, then you can add a comment";

/**
 * Turns an eligibility reason into wording that tells the shopper what to do next.
 *
 * @returns the hint, or `null` when the shopper may rate and needs no explanation
 */
export function eligibilityHint(reason: ReviewEligibilityReason): string | null {
    switch (reason) {
        case "NOT_PURCHASED":
            return NOT_PURCHASED_MESSAGE;
        case "ALREADY_REVIEWED":
            return ALREADY_REVIEWED_MESSAGE;
        default:
            return null;
    }
}
