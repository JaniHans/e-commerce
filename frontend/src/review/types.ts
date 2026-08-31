/**
 * Review API types aligned with docs/api/openapi.yaml CreateReviewRequest / Review /
 * ReviewSummary / ReviewHelpful / ReviewEligibility.
 */

import type { ErrorResponse } from "../auth/types.ts";
import type { PageResponse } from "../product/types.ts";

export type CreateReviewRequest = {
    productId: string;
    rating: number;
    comment?: string;
};

export type ReviewResponse = {
    id: string;
    productId: string;
    rating: number;
    comment: string;
    createdAt: string;
};

/** Allow-listed `sort` values for the public review list. */
export type ReviewSort = "helpful" | "newest" | "rating";

export const REVIEW_SORT_VALUES: readonly ReviewSort[] = ["helpful", "newest", "rating"] as const;

export type ReviewSummaryResponse = {
    id: string;
    productId: string;
    rating: number;
    comment: string;
    createdAt: string;
    authorDisplayName: string;
    helpfulCount: number;
    votedByCurrentUser: boolean;
    staffReplies?: readonly StaffCommentResponse[];
};

export type StaffCommentResponse = {
    id: string;
    productId: string;
    reviewId: string | null;
    body: string;
    authorDisplayName: string;
    createdAt: string;
};

export type ReviewPageResponse = PageResponse<ReviewSummaryResponse> & {
    staffComments: readonly StaffCommentResponse[];
};

export type ListReviewsParams = {
    sort?: ReviewSort;
    page?: number;
    size?: number;
};

export type ReviewHelpfulResponse = {
    reviewId: string;
    helpfulCount: number;
    voted: boolean;
};

/** Body of `PUT /api/reviews/{reviewId}/comment`; a blank value clears the comment. */
export type UpdateReviewCommentRequest = {
    comment: string;
};

/** Why the current user may not review a product, or `ELIGIBLE` when they may. */
export type ReviewEligibilityReason = "ELIGIBLE" | "NOT_PURCHASED" | "ALREADY_REVIEWED";

export type ReviewEligibility = {
    productId: string;
    canReview: boolean;
    reason: ReviewEligibilityReason;
};

export type ReviewEligibilityListResponse = {
    items: ReviewEligibility[];
};

export type CreateReviewResult = ReviewResponse | ErrorResponse;
export type UpdateCommentResult = ReviewResponse | ErrorResponse;
export type ListReviewsResult = ReviewPageResponse | ErrorResponse;
export type ReviewHelpfulResult = ReviewHelpfulResponse | ErrorResponse;
export type ReviewEligibilityResult = ReviewEligibilityListResponse | ErrorResponse;
export type StaffCommentResult = StaffCommentResponse | ErrorResponse;
export type DeleteReviewResult = { success: true; kind: "deleted" } | ErrorResponse;

/** `null` is the 204 answer: the account has not reviewed this product. */
export type MyReviewResult = ReviewResponse | null | ErrorResponse;

/**
 * Narrows any review result to the error branch.
 */
export function isReviewError(
    result:
        | CreateReviewResult
        | UpdateCommentResult
        | ListReviewsResult
        | ReviewHelpfulResult
        | ReviewEligibilityResult
        | StaffCommentResult
        | DeleteReviewResult
        | MyReviewResult,
): result is ErrorResponse {
    return result !== null && "kind" in result && result.kind === "error";
}
