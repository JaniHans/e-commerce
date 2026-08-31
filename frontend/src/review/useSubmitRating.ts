/**
 * Submits a 1–5 star rating for one product.
 *
 * Shared by the catalog card and the product page so both send the same rating-only body
 * and explain a rejected submit with the same wording. The comment is written separately
 * through `PUT /api/reviews/{reviewId}/comment`.
 */
import { useCallback, useState } from "react";
import { useNavigate } from "react-router";
import { useAuth } from "../context/useAuth.ts";
import { reviewApi } from "./api.ts";
import { NOT_PURCHASED_MESSAGE } from "./messages.ts";
import { isReviewError, type ReviewResponse } from "./types.ts";

export type UseSubmitRatingResult = {
    submitting: boolean;
    errorMessage: string | null;
    /** Clears the error, e.g. when the card is reused for another product. */
    clearError: () => void;
    /** @returns the created review, or `null` when the submit was redirected or rejected */
    submitRating: (rating: number) => Promise<ReviewResponse | null>;
};

/**
 * @param productId product being rated
 * @returns submit state plus the action; anonymous visitors are sent to login instead
 */
export function useSubmitRating(productId: string): UseSubmitRatingResult {
    const navigate = useNavigate();
    const { authenticatedSession } = useAuth();
    const accessToken = authenticatedSession?.accessToken;

    const [submitting, setSubmitting] = useState(false);
    const [errorMessage, setErrorMessage] = useState<string | null>(null);

    const clearError = useCallback(() => setErrorMessage(null), []);

    const submitRating = useCallback(async (rating: number): Promise<ReviewResponse | null> => {
        setErrorMessage(null);

        if (!accessToken) {
            navigate("/login");
            return null;
        }

        setSubmitting(true);
        const result = await reviewApi.createReview(accessToken, {
            productId,
            rating,
            comment: "",
        });
        setSubmitting(false);

        if (isReviewError(result)) {
            setErrorMessage(
                result.problemCode === "REVIEW_NOT_PURCHASED"
                    ? NOT_PURCHASED_MESSAGE
                    : result.message,
            );
            return null;
        }

        return result;
    }, [accessToken, navigate, productId]);

    return { submitting, errorMessage, clearError, submitRating };
}
