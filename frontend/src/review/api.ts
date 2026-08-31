/**
 * Product review API client.
 *
 * Wraps the shared axios httpClient for the review endpoints documented in
 * docs/api/openapi.yaml (`POST /api/reviews`, `PUT /api/reviews/{reviewId}/comment`,
 * `GET /api/products/{productId}/reviews`, `POST|DELETE /api/reviews/{reviewId}/helpful`,
 * `GET /api/reviews/me`, `GET /api/reviews/eligibility`).
 */
import axios, { type AxiosResponse } from "axios";
import { httpClient } from "../axios/httpClient.ts";
import type { ErrorResponse } from "../auth/types.ts";
import type {
    CreateReviewRequest,
    CreateReviewResult,
    DeleteReviewResult,
    ListReviewsParams,
    ListReviewsResult,
    MyReviewResult,
    ReviewEligibilityListResponse,
    ReviewEligibilityResult,
    ReviewHelpfulResponse,
    ReviewHelpfulResult,
    ReviewPageResponse,
    ReviewResponse,
    StaffCommentResponse,
    StaffCommentResult,
    UpdateCommentResult,
    UpdateReviewCommentRequest,
} from "./types.ts";

/**
 * Builds an Authorization header for authenticated review endpoints.
 */
function bearer(accessToken: string): { headers: { Authorization: string } } {
    return { headers: { Authorization: `Bearer ${accessToken}` } };
}

/**
 * The review list is public, so the token is attached only when the reader is signed in.
 * Without it the server still answers, with `votedByCurrentUser` false on every row.
 */
function optionalBearer(accessToken?: string): { headers: Record<string, string> } {
    return accessToken ? { headers: { Authorization: `Bearer ${accessToken}` } } : { headers: {} };
}

/**
 * Type-safe client for product review endpoints.
 */
class ReviewApi {
    private async handleResponse<TResponse, TResult>(
        call: Promise<AxiosResponse<TResponse>>,
        onSuccess: (data: TResponse) => TResult,
        fallbackTitle: string,
    ): Promise<TResult | ErrorResponse> {
        try {
            const { data } = await call;
            return onSuccess(data);
        } catch (error) {
            return this.toErrorResponse(error, fallbackTitle);
        }
    }

    private toErrorResponse(error: unknown, fallbackTitle: string): ErrorResponse {
        if (axios.isAxiosError(error) && error.response) {
            const problem = error.response.data as {
                title?: string;
                detail?: string;
                code?: string;
            };
            const problemCode = typeof problem?.code === "string" ? problem.code : undefined;
            return {
                success: false,
                code: error.response.status,
                title: problem?.title ?? fallbackTitle,
                message: problem?.detail ?? "The server could not process the request",
                kind: "error",
                problemCode,
            };
        }
        return {
            success: false,
            title: "Bad Gateway",
            code: 502,
            message: "The server returned an incomplete request",
            kind: "error",
        };
    }

    /**
     * Creates a 1–5 star product review for the authenticated user.
     *
     * Rejects with `problemCode` `REVIEW_NOT_PURCHASED` (403) when the account never
     * bought the product.
     */
    async createReview(accessToken: string, body: CreateReviewRequest): Promise<CreateReviewResult> {
        return this.handleResponse<ReviewResponse, ReviewResponse>(
            httpClient.post("/reviews", body, bearer(accessToken)),
            (data) => data,
            "Could not submit rating",
        );
    }

    /**
     * Writes the comment on a review the account already owns. The rating is untouched,
     * which is what lets a shopper rate from a catalog card and add the text later.
     */
    async updateComment(
        accessToken: string,
        reviewId: string,
        comment: string,
    ): Promise<UpdateCommentResult> {
        const body: UpdateReviewCommentRequest = { comment };
        return this.handleResponse<ReviewResponse, ReviewResponse>(
            httpClient.put(`/reviews/${reviewId}/comment`, body, bearer(accessToken)),
            (data) => data,
            "Could not save your comment",
        );
    }

    /**
     * Reads the account's own review of one product, so the product page knows which
     * review to attach a comment to and what text to prefill.
     *
     * @returns the review, or `null` when the server answers 204 (nothing reviewed yet)
     */
    async getMyReview(accessToken: string, productId: string): Promise<MyReviewResult> {
        try {
            const response = await httpClient.get<ReviewResponse | "">("/reviews/me", {
                params: { productId },
                ...bearer(accessToken),
            });
            return response.status === 204 ? null : (response.data as ReviewResponse);
        } catch (error) {
            return this.toErrorResponse(error, "Could not load your review");
        }
    }

    /**
     * Lists reviews for one product. Defaults to helpfulness order on the server.
     */
    async listReviews(
        productId: string,
        params: ListReviewsParams = {},
        accessToken?: string,
    ): Promise<ListReviewsResult> {
        return this.handleResponse<ReviewPageResponse, ReviewPageResponse>(
            httpClient.get(`/products/${productId}/reviews`, {
                params,
                ...optionalBearer(accessToken),
            }),
            (data) => data,
            "Could not load reviews",
        );
    }

    /**
     * Marks a review as helpful. Voting twice is a no-op on the server.
     */
    async voteHelpful(accessToken: string, reviewId: string): Promise<ReviewHelpfulResult> {
        return this.handleResponse<ReviewHelpfulResponse, ReviewHelpfulResponse>(
            httpClient.post(`/reviews/${reviewId}/helpful`, undefined, bearer(accessToken)),
            (data) => data,
            "Could not record your vote",
        );
    }

    /**
     * Withdraws a previous helpfulness vote.
     */
    async removeHelpfulVote(accessToken: string, reviewId: string): Promise<ReviewHelpfulResult> {
        return this.handleResponse<ReviewHelpfulResponse, ReviewHelpfulResponse>(
            httpClient.delete(`/reviews/${reviewId}/helpful`, bearer(accessToken)),
            (data) => data,
            "Could not withdraw your vote",
        );
    }

    /**
     * Resolves review eligibility for a whole catalog page in one request, so each card
     * can disable its rating control with a reason instead of failing on submit.
     */
    async getEligibility(accessToken: string, productIds: string[]): Promise<ReviewEligibilityResult> {
        if (productIds.length === 0) {
            return { items: [] };
        }
        return this.handleResponse<ReviewEligibilityListResponse, ReviewEligibilityListResponse>(
            httpClient.get("/reviews/eligibility", {
                params: { productIds: productIds.join(",") },
                ...bearer(accessToken),
            }),
            (data) => data,
            "Could not check review eligibility",
        );
    }

    /**
     * Posts a store comment on a product (ADMIN). Does not affect rating aggregates.
     */
    async createProductComment(
        accessToken: string,
        productId: string,
        body: string,
    ): Promise<StaffCommentResult> {
        return this.handleResponse<StaffCommentResponse, StaffCommentResponse>(
            httpClient.post(`/admin/products/${productId}/comments`, { body }, bearer(accessToken)),
            (data) => data,
            "Could not post store comment",
        );
    }

    /**
     * Replies to a customer review as the store (ADMIN).
     */
    async replyToReview(accessToken: string, reviewId: string, body: string): Promise<StaffCommentResult> {
        return this.handleResponse<StaffCommentResponse, StaffCommentResponse>(
            httpClient.post(`/admin/reviews/${reviewId}/replies`, { body }, bearer(accessToken)),
            (data) => data,
            "Could not post reply",
        );
    }

    /**
     * Permanently deletes a customer review (ADMIN).
     */
    async deleteReview(accessToken: string, reviewId: string): Promise<DeleteReviewResult> {
        return this.handleResponse<void, { success: true; kind: "deleted" }>(
            httpClient.delete(`/admin/reviews/${reviewId}`, bearer(accessToken)),
            () => ({ success: true, kind: "deleted" }),
            "Could not delete review",
        );
    }

    /**
     * Soft-deletes a store comment or reply (ADMIN).
     */
    async deleteStaffComment(accessToken: string, commentId: string): Promise<DeleteReviewResult> {
        return this.handleResponse<void, { success: true; kind: "deleted" }>(
            httpClient.delete(`/admin/staff-comments/${commentId}`, bearer(accessToken)),
            () => ({ success: true, kind: "deleted" }),
            "Could not delete store comment",
        );
    }
}

export const reviewApi = new ReviewApi();
