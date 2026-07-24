/**
 * Product review API client.
 *
 * Wraps the shared axios httpClient for authenticated review creation
 * documented in docs/api/openapi.yaml (`POST /api/reviews`).
 */
import axios, { type AxiosResponse } from "axios";
import { httpClient } from "../axios/httpClient.ts";
import type { ErrorResponse } from "../auth/types.ts";
import type { CreateReviewRequest, CreateReviewResult, ReviewResponse } from "./types.ts";

/**
 * Builds an Authorization header for authenticated review endpoints.
 */
function bearer(accessToken: string): { headers: { Authorization: string } } {
    return { headers: { Authorization: `Bearer ${accessToken}` } };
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
            const problem = error.response.data as { title?: string; detail?: string };
            return {
                success: false,
                code: error.response.status,
                title: problem?.title ?? fallbackTitle,
                message: problem?.detail ?? "The server could not process the request",
                kind: "error",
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
     */
    async createReview(accessToken: string, body: CreateReviewRequest): Promise<CreateReviewResult> {
        return this.handleResponse<ReviewResponse, ReviewResponse>(
            httpClient.post("/reviews", body, bearer(accessToken)),
            (data) => data,
            "Could not submit rating",
        );
    }
}

export const reviewApi = new ReviewApi();
