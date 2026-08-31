/**
 * Full review block for the product detail page.
 *
 * Combines the shopper's own review panel (rating plus comment) with the public list,
 * its sort control, and paging. Rating and comment go to separate endpoints: the stars
 * create the review, the form fills in its text afterwards.
 */
import { useAuth } from "../../../context/useAuth.ts";
import { eligibilityHint, RATE_BEFORE_COMMENT_MESSAGE } from "../../../review/messages.ts";
import type { ReviewEligibilityReason, ReviewResponse } from "../../../review/types.ts";
import { useMyReview } from "../../../review/useMyReview.ts";
import { useProductReviews } from "../../../review/useProductReviews.ts";
import { useReviewEligibility } from "../../../review/useReviewEligibility.ts";
import { useSubmitRating } from "../../../review/useSubmitRating.ts";
import ProductCommentForm from "./ProductCommentForm.tsx";
import ProductReviewList from "./ProductReviewList.tsx";
import ProductReviewSortSelect from "./ProductReviewSortSelect.tsx";
import ProductStarRating from "./ProductStarRating.tsx";
import StarRatingDisplay from "./StarRatingDisplay.tsx";

type ProductReviewSectionProps = {
    productId: string;
    ratingAvg: number;
    ratingCount: number;
    /** Lets the page refresh its rating aggregate after the shopper rates. */
    onReviewCreated: () => void;
};

/**
 * Explains a disabled rating control on this page.
 *
 * ALREADY_REVIEWED gets no hint here: the panel already shows the shopper their own stars
 * and the comment form, which says more than the wording a catalog card would use.
 */
function ratingHint(reason: ReviewEligibilityReason | undefined): string | null {
    if (reason === undefined || reason === "ALREADY_REVIEWED") {
        return null;
    }
    return eligibilityHint(reason);
}

/**
 * Renders the reviews section anchored at `#reviews`.
 */
function ProductReviewSection({
    productId,
    ratingAvg,
    ratingCount,
    onReviewCreated,
}: ProductReviewSectionProps) {
    const { authenticatedSession } = useAuth();
    const signedIn = authenticatedSession != null;

    const eligibility = useReviewEligibility([productId]);
    const { myReview, applyReview } = useMyReview(productId);
    const { submitting, errorMessage: rateError, submitRating } = useSubmitRating(productId);
    const {
        reviews,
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
    } = useProductReviews(productId);

    const blockedHint = ratingHint(eligibility.get(productId)?.reason);
    const ratingLocked = myReview !== null || blockedHint !== null;

    async function handleRate(rating: number): Promise<void> {
        const created = await submitRating(rating);
        if (!created) {
            return;
        }
        applyReview(created);
        reload();
        onReviewCreated();
    }

    function handleCommentSaved(saved: ReviewResponse): void {
        applyReview(saved);
        reload();
    }

    return (
        <section id="reviews" className="mt-14 scroll-mt-8">
            <div className="flex flex-wrap items-center justify-between gap-4 border-b border-amber-100 pb-4">
                <div className="flex flex-wrap items-center gap-3">
                    <h2 className="text-2xl font-semibold text-stone-950">Customer reviews</h2>
                    <StarRatingDisplay value={Math.round(ratingAvg)} />
                    <span className="text-sm text-stone-600">
                        {ratingAvg.toFixed(1)} · {ratingCount} review{ratingCount === 1 ? "" : "s"}
                    </span>
                </div>
                <ProductReviewSortSelect value={sort} disabled={loading} onChange={changeSort} />
            </div>

            <div className="mt-6 rounded-md border border-amber-100 bg-white p-5 shadow-sm">
                <h3 className="text-sm font-semibold uppercase tracking-wide text-amber-700">
                    Your review
                </h3>

                <div className="mt-3 flex flex-wrap items-center gap-3">
                    <ProductStarRating
                        value={myReview?.rating ?? 0}
                        disabled={submitting || ratingLocked}
                        onRate={(rating) => void handleRate(rating)}
                    />
                    {!signedIn && (
                        <span className="text-xs text-stone-500">Sign in to rate this product</span>
                    )}
                </div>

                {blockedHint && !rateError && (
                    <p className="mt-2 text-xs text-stone-500">{blockedHint}</p>
                )}
                {rateError && (
                    <p className="mt-2 text-xs text-red-600" role="alert">
                        {rateError}
                    </p>
                )}

                {myReview ? (
                    <ProductCommentForm
                        key={myReview.id}
                        reviewId={myReview.id}
                        initialComment={myReview.comment}
                        onSaved={handleCommentSaved}
                    />
                ) : (
                    signedIn && !blockedHint && (
                        <p className="mt-3 text-sm text-stone-600">{RATE_BEFORE_COMMENT_MESSAGE}</p>
                    )
                )}
            </div>

            {voteErrorMessage && (
                <p className="mt-4 text-xs text-red-600" role="alert">
                    {voteErrorMessage}
                </p>
            )}

            <div className="mt-4">
                <ProductReviewList
                    reviews={reviews}
                    loading={loading}
                    errorMessage={errorMessage}
                    canVote={signedIn}
                    onToggleHelpful={(review) => void toggleHelpful(review)}
                />
            </div>

            {totalPages > 1 && (
                <div className="mt-4 flex flex-wrap items-center justify-between gap-3">
                    <p className="text-sm text-stone-500">
                        Page {page + 1} of {totalPages} · {totalElements} review
                        {totalElements === 1 ? "" : "s"}
                    </p>
                    <div className="flex gap-2">
                        <button
                            type="button"
                            disabled={page === 0}
                            onClick={() => changePage(page - 1)}
                            className="rounded-md border border-amber-200 bg-white px-4 py-2 text-sm font-semibold text-stone-800 transition hover:bg-amber-50 disabled:cursor-not-allowed disabled:text-stone-400"
                        >
                            Previous
                        </button>
                        <button
                            type="button"
                            disabled={page + 1 >= totalPages}
                            onClick={() => changePage(page + 1)}
                            className="rounded-md border border-amber-200 bg-white px-4 py-2 text-sm font-semibold text-stone-800 transition hover:bg-amber-50 disabled:cursor-not-allowed disabled:text-stone-400"
                        >
                            Next
                        </button>
                    </div>
                </div>
            )}
        </section>
    );
}

export default ProductReviewSection;
