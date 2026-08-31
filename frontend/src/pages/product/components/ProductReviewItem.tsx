/**
 * One review in the public product review list, with optional ADMIN reply and delete.
 */
import { useState } from "react";
import type { ReviewSummaryResponse, StaffCommentResponse } from "../../../review/types.ts";
import StaffCommentForm from "./StaffCommentForm.tsx";
import StarRatingDisplay from "./StarRatingDisplay.tsx";

type ProductReviewItemProps = {
    review: ReviewSummaryResponse;
    /** False for anonymous readers, who may read the list but not vote on it. */
    canVote: boolean;
    isAdmin: boolean;
    onToggleHelpful: (review: ReviewSummaryResponse) => void;
    onReply: (reviewId: string, body: string) => Promise<string | null>;
    onDeleteReview: (review: ReviewSummaryResponse) => Promise<void>;
    onDeleteStaffComment: (comment: StaffCommentResponse) => Promise<void>;
};

const DATE_FORMAT = new Intl.DateTimeFormat("en-GB", {
    day: "numeric",
    month: "short",
    year: "numeric",
});

function formatDate(createdAt: string): string {
    const parsed = new Date(createdAt);
    return Number.isNaN(parsed.getTime()) ? "" : DATE_FORMAT.format(parsed);
}

/**
 * Renders the author, rating, comment, store replies, and admin actions for one review.
 */
function ProductReviewItem({
    review,
    canVote,
    isAdmin,
    onToggleHelpful,
    onReply,
    onDeleteReview,
    onDeleteStaffComment,
}: ProductReviewItemProps) {
    const date = formatDate(review.createdAt);
    const [showReply, setShowReply] = useState(false);
    const staffReplies = review.staffReplies ?? [];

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

            {staffReplies.length > 0 && (
                <ul className="mt-4 space-y-3 border-l-2 border-amber-200 pl-4">
                    {staffReplies.map((reply) => (
                        <li key={reply.id}>
                            <p className="text-xs font-semibold uppercase tracking-wide text-amber-700">
                                {reply.authorDisplayName}
                                {formatDate(reply.createdAt) ? ` · ${formatDate(reply.createdAt)}` : ""}
                            </p>
                            <p className="mt-1 text-sm leading-6 text-stone-700">{reply.body}</p>
                            {isAdmin && (
                                <button
                                    type="button"
                                    onClick={() => void onDeleteStaffComment(reply)}
                                    className="mt-1 text-xs font-semibold text-red-700 hover:underline"
                                >
                                    Delete store reply
                                </button>
                            )}
                        </li>
                    ))}
                </ul>
            )}

            {isAdmin && (
                <div className="mt-3 flex flex-wrap gap-2">
                    <button
                        type="button"
                        onClick={() => setShowReply((open) => !open)}
                        className="rounded-md border border-amber-200 bg-white px-3 py-1.5 text-xs font-semibold text-stone-800 transition hover:bg-amber-50"
                    >
                        {showReply ? "Cancel reply" : "Reply"}
                    </button>
                    <button
                        type="button"
                        onClick={() => void onDeleteReview(review)}
                        className="rounded-md border border-red-200 bg-white px-3 py-1.5 text-xs font-semibold text-red-700 transition hover:bg-red-50"
                    >
                        Delete comment
                    </button>
                </div>
            )}

            {isAdmin && showReply && (
                <StaffCommentForm
                    label="Store reply"
                    placeholder="Reply to this customer"
                    submitLabel="Post reply"
                    onSubmit={async (body) => {
                        const error = await onReply(review.id, body);
                        if (error === null) {
                            setShowReply(false);
                        }
                        return error;
                    }}
                />
            )}
        </article>
    );
}

export default ProductReviewItem;
