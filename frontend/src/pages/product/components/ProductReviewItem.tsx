/**
 * One review in the public product review list.
 */
import type { ReviewSummaryResponse } from "../../../review/types.ts";
import StarRatingDisplay from "./StarRatingDisplay.tsx";

type ProductReviewItemProps = {
    review: ReviewSummaryResponse;
    /** False for anonymous readers, who may read the list but not vote on it. */
    canVote: boolean;
    onToggleHelpful: (review: ReviewSummaryResponse) => void;
};

const DATE_FORMAT = new Intl.DateTimeFormat("en-GB", {
    day: "numeric",
    month: "short",
    year: "numeric",
});

/**
 * Formats the review timestamp, tolerating a row saved before the column was populated.
 */
function formatDate(createdAt: string): string {
    const parsed = new Date(createdAt);
    return Number.isNaN(parsed.getTime()) ? "" : DATE_FORMAT.format(parsed);
}

/**
 * Renders the author, rating, comment, and the helpfulness toggle for one review.
 */
function ProductReviewItem({ review, canVote, onToggleHelpful }: ProductReviewItemProps) {
    const date = formatDate(review.createdAt);

    return (
        <article className="border-b border-amber-100 py-5 last:border-b-0">
            <div className="flex flex-wrap items-center gap-x-3 gap-y-1">
                <StarRatingDisplay value={review.rating} size="text-sm" />
                <span className="text-sm font-semibold text-stone-900">{review.authorDisplayName}</span>
                {date && <span className="text-xs text-stone-500">{date}</span>}
            </div>

            {review.comment ? (
                <p className="mt-2 text-sm leading-6 text-stone-700">{review.comment}</p>
            ) : (
                <p className="mt-2 text-sm italic text-stone-400">Rating only, no comment left</p>
            )}

            <button
                type="button"
                disabled={!canVote}
                aria-pressed={review.votedByCurrentUser}
                title={canVote ? undefined : "Sign in to vote"}
                onClick={() => onToggleHelpful(review)}
                className={`mt-3 inline-flex items-center gap-1.5 rounded-md border px-3 py-1.5 text-xs font-semibold transition disabled:cursor-not-allowed disabled:opacity-60 ${
                    review.votedByCurrentUser
                        ? "border-amber-300 bg-amber-50 text-amber-800"
                        : "border-amber-200 bg-white text-stone-700 hover:bg-amber-50"
                }`}
            >
                <svg
                    aria-hidden="true"
                    viewBox="0 0 24 24"
                    fill="none"
                    stroke="currentColor"
                    strokeWidth="1.8"
                    strokeLinecap="round"
                    strokeLinejoin="round"
                    className="h-3.5 w-3.5"
                >
                    <path d="M7 22V11l5-9a2.5 2.5 0 0 1 2.4 3.2L13.5 9H19a2 2 0 0 1 2 2.4l-1.6 8A2 2 0 0 1 17.4 21H7Z" />
                    <path d="M7 11H3v11h4" />
                </svg>
                Helpful ({review.helpfulCount})
            </button>
        </article>
    );
}

export default ProductReviewItem;
