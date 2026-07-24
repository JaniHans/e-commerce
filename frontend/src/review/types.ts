/**
 * Review API types aligned with docs/api/openapi.yaml CreateReviewRequest / Review.
 */

import type { ErrorResponse } from "../auth/types.ts";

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

export type CreateReviewResult = ReviewResponse | ErrorResponse;
