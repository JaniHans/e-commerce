/**
 * Full review block for the product detail page.
 *
 * Combines the shopper's own review panel (rating plus comment) with the public list,
 * its sort control, and paging. Rating and comment go to separate endpoints: the stars
 * create the review, the form fills in its text afterwards. ADMIN sessions also get a
 * store-comment form, replies, and customer-review deletion.
 */
import { useAuth } from "../../../context/useAuth.ts";
import { eligibilityHint, RATE_BEFORE_COMMENT_MESSAGE } from "../../../review/messages.ts";
import { reviewApi } from "../../../review/api.ts";
import { isReviewError, type ReviewEligibilityReason, type ReviewResponse, type ReviewSummaryResponse, type StaffCommentResponse } from "../../../review/types.ts";
import { useMyReview } from "../../../review/useMyReview.ts";
import { useProductReviews } from "../../../review/useProductReviews.ts";
import { useReviewEligibility } from "../../../review/useReviewEligibility.ts";
import { useSubmitRating } from "../../../review/useSubmitRating.ts";
import ProductCommentForm from "./ProductCommentForm.tsx";
import ProductReviewList from "./ProductReviewList.tsx";
import ProductReviewSortSelect from "./ProductReviewSortSelect.tsx";
import ProductStarRating from "./ProductStarRating.tsx";
import StaffCommentForm from "./StaffCommentForm.tsx";
import StarRatingDisplay from "./StarRatingDisplay.tsx";

const ADMIN_AUTHORITY = "ADMIN";

type ProductReviewSectionProps = {
    productId: string;
    ratingAvg: number;
    ratingCount: number;
    /** Lets the page refresh its rating aggregate after the shopper rates. */
    onReviewCreated: () => void;
};

function ratingHint(reason: ReviewEligibilityReason | undefined): string | null {
    if (reason === undefined || reason === "ALREADY_REVIEWED") {
        return null;
    }
    return eligibilityHint(reason);
}

function formatStaffDate(createdAt: string): string {
    const parsed = new Date(createdAt);
    if (Number.isNaN(parsed.getTime())) {
        return "";
    }
    return new Intl.DateTimeFormat("en-GB", {
        day: "numeric",
        month: "short",
        year: "numeric",
    }).format(parsed);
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
    const isAdmin = authenticatedSession?.authority === ADMIN_AUTHORITY;
    const accessToken = authenticatedSession?.accessToken;

    const eligibility = useReviewEligibility([productId]);
    const { myReview, applyReview } = useMyReview(productId);
    const { submitting, errorMessage: rateError, submitRating } = useSubmitRating(productId);
    const {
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
    } = useProductReviews(productId);

    const blockedHint = ratingHint(eligibility.get(productId)?.reason);
    const ratingLocked = myReview !== null || blockedHint !== null || isAdmin;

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

    async function handleStoreComment(body: string): Promise<string | null> {
        if (!accessToken) {
            return "Your session expired. Sign in again.";
        }
        const result = await reviewApi.createProductComment(accessToken, productId, body);
        if (isReviewError(result)) {
            return result.message;
        }
        reload();
        return null;
    }

    async function handleReply(reviewId: string, body: string): Promise<string | null> {
        if (!accessToken) {
            return "Your session expired. Sign in again.";
        }
        const result = await reviewApi.replyToReview(accessToken, reviewId, body);
        if (isReviewError(result)) {
            return result.message;
        }
        reload();
        return null;
    }

    async function handleDeleteReview(review: ReviewSummaryResponse): Promise<void> {
        if (!accessToken) {
            return;
        }
        const confirmed = window.confirm(
            "Delete this customer's review? The rating will also be removed from the product average.",
        );
        if (!confirmed) {
            return;
        }
        const result = await reviewApi.deleteReview(accessToken, review.id);
        if (!isReviewError(result)) {
            reload();
            onReviewCreated();
        }
    }

    async function handleDeleteStaffComment(comment: StaffCommentResponse): Promise<void> {
        if (!accessToken) {
            return;
        }
        const confirmed = window.confirm("Delete this store comment?");
        if (!confirmed) {
            return;
        }
        const result = await reviewApi.deleteStaffComment(accessToken, comment.id);
        if (!isReviewError(result)) {
            reload();
        }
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

            {isAdmin && (
                <div className="mt-6 rounded-md border border-amber-100 bg-white p-5 shadow-sm">
                    <h3 className="text-sm font-semibold uppercase tracking-wide text-amber-700">
                        Store comment
                    </h3>
                    <p className="mt-1 text-sm text-stone-600">
                        Visible on this product. Does not change the star rating.
                    </p>
                    <StaffCommentForm
                        label="Comment"
                        placeholder="Write a store comment for this product"
                        submitLabel="Post store comment"
                        onSubmit={handleStoreComment}
                    />
                </div>
            )}

            {staffComments.length > 0 && (
                <div className="mt-6 rounded-md border border-amber-100 bg-[#fffdf7] p-5">
                    <h3 className="text-sm font-semibold uppercase tracking-wide text-amber-700">
                        From the store
                    </h3>
                    <ul className="mt-3 space-y-4">
                        {staffComments.map((comment) => (
                            <li key={comment.id}>
                                <p className="text-xs font-semibold text-stone-500">
                                    {comment.authorDisplayName}
                                    {formatStaffDate(comment.createdAt)
                                        ? ` · ${formatStaffDate(comment.createdAt)}`
                                        : ""}
                                </p>
                                <p className="mt-1 text-sm leading-6 text-stone-700">{comment.body}</p>
                                {isAdmin && (
                                    <button
                                        type="button"
                                        onClick={() => void handleDeleteStaffComment(comment)}
                                        className="mt-1 text-xs font-semibold text-red-700 hover:underline"
                                    >
                                        Delete store comment
                                    </button>
                                )}
                            </li>
                        ))}
                    </ul>
                </div>
            )}

            {!isAdmin && (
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
            )}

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
                    canVote={signedIn && !isAdmin}
                    isAdmin={isAdmin}
                    onToggleHelpful={(review) => void toggleHelpful(review)}
                    onReply={handleReply}
                    onDeleteReview={handleDeleteReview}
                    onDeleteStaffComment={handleDeleteStaffComment}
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
