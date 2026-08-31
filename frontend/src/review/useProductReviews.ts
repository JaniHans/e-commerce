/**
 * Loads one page of public reviews for a product and keeps helpfulness votes in sync.
 *
 * The list is public, so it loads for anonymous visitors too; the access token is only
 * attached so the server can mark which rows the reader already voted on.
 */
import { useCallback, useEffect, useState } from "react";
import { useAuth } from "../context/useAuth.ts";
import { reviewApi } from "./api.ts";
import { isReviewError, type ReviewSort, type ReviewSummaryResponse, type StaffCommentResponse } from "./types.ts";

const PAGE_SIZE = 5;

export type UseProductReviewsResult = {
    reviews: ReviewSummaryResponse[];
    staffComments: readonly StaffCommentResponse[];
    sort: ReviewSort;
    page: number;
    totalPages: number;
    totalElements: number;
    loading: boolean;
    errorMessage: string | null;
    /** Set when a vote failed; the list itself stays usable. */
    voteErrorMessage: string | null;
    changeSort: (sort: ReviewSort) => void;
    changePage: (page: number) => void;
    /** Re-reads the current page, e.g. after the reader posts their own review. */
    reload: () => void;
    toggleHelpful: (review: ReviewSummaryResponse) => Promise<void>;
};

/**
 * @param productId product whose reviews to read, or `undefined` while the route resolves
 */
export function useProductReviews(productId: string | undefined): UseProductReviewsResult {
    const { authenticatedSession } = useAuth();
    const accessToken = authenticatedSession?.accessToken;

    const [sort, setSort] = useState<ReviewSort>("helpful");
    const [page, setPage] = useState(0);
    const [reviews, setReviews] = useState<ReviewSummaryResponse[]>([]);
    const [staffComments, setStaffComments] = useState<readonly StaffCommentResponse[]>([]);
    const [totalPages, setTotalPages] = useState(0);
    const [totalElements, setTotalElements] = useState(0);
    const [errorMessage, setErrorMessage] = useState<string | null>(null);
    const [voteErrorMessage, setVoteErrorMessage] = useState<string | null>(null);
    const [reloadCounter, setReloadCounter] = useState(0);

    // Identifies the page the caller currently wants. Comparing it with the key of the
    // page already in state derives `loading`, which avoids a state write per request.
    const requestKey = productId
        ? `${productId}|${sort}|${page}|${accessToken ?? ""}|${reloadCounter}`
        : null;
    const [loadedKey, setLoadedKey] = useState<string | null>(null);
    const loading = requestKey !== null && loadedKey !== requestKey;

    useEffect(() => {
        if (!productId || requestKey === null) {
            return;
        }

        let cancelled = false;

        async function load(id: string): Promise<void> {
            const result = await reviewApi.listReviews(
                id,
                { sort, page, size: PAGE_SIZE },
                accessToken,
            );
            if (cancelled) {
                return;
            }
            if (isReviewError(result)) {
                setErrorMessage(result.message);
                setReviews([]);
                setStaffComments([]);
                setTotalPages(0);
                setTotalElements(0);
            } else {
                setErrorMessage(null);
                setReviews(result.content);
                setStaffComments(result.staffComments ?? []);
                setTotalPages(result.totalPages);
                setTotalElements(result.totalElements);
            }
            setLoadedKey(requestKey);
        }

        void load(productId);
        return () => {
            cancelled = true;
        };
    }, [productId, sort, page, accessToken, requestKey]);

    const changeSort = useCallback((next: ReviewSort) => {
        setSort(next);
        setPage(0);
    }, []);

    const changePage = useCallback((next: number) => {
        setPage(Math.max(next, 0));
    }, []);

    const reload = useCallback(() => {
        setReloadCounter((previous) => previous + 1);
    }, []);

    const toggleHelpful = useCallback(async (review: ReviewSummaryResponse): Promise<void> => {
        if (!accessToken) {
            return;
        }
        setVoteErrorMessage(null);

        const result = review.votedByCurrentUser
            ? await reviewApi.removeHelpfulVote(accessToken, review.id)
            : await reviewApi.voteHelpful(accessToken, review.id);

        if (isReviewError(result)) {
            setVoteErrorMessage(result.message);
            return;
        }

        setReviews((previous) =>
            previous.map((row) =>
                row.id === result.reviewId
                    ? { ...row, helpfulCount: result.helpfulCount, votedByCurrentUser: result.voted }
                    : row,
            ),
        );
    }, [accessToken]);

    return {
        reviews,
        staffComments,
        sort,
        page,
        totalPages,
        totalElements,
        loading,
        errorMessage,
        voteErrorMessage,
        changeSort,
        changePage,
        reload,
        toggleHelpful,
    };
}
