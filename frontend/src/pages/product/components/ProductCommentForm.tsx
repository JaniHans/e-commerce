/**
 * Writes the comment on the shopper's existing review.
 *
 * The rating is submitted separately, so this form only appears once the shopper has
 * rated the product and always targets an existing review id.
 */
import { useState } from "react";
import { useAuth } from "../../../context/useAuth.ts";
import { reviewApi } from "../../../review/api.ts";
import { isReviewError, type ReviewResponse } from "../../../review/types.ts";

/** Mirrors the `review.comment VARCHAR(255)` column and the DTO's @Size cap. */
const MAX_COMMENT_LENGTH = 255;

type ProductCommentFormProps = {
    reviewId: string;
    initialComment: string;
    onSaved: (review: ReviewResponse) => void;
};

/**
 * Renders a length-capped comment editor for one review.
 *
 * The draft is seeded from `initialComment` on mount only. Callers that switch to a
 * different review must remount this form with a `key`, which is also what keeps the
 * draft and the saved confirmation alive across a successful save.
 */
function ProductCommentForm({ reviewId, initialComment, onSaved }: ProductCommentFormProps) {
    const { authenticatedSession } = useAuth();

    const [comment, setComment] = useState(initialComment);
    const [saving, setSaving] = useState(false);
    const [errorMessage, setErrorMessage] = useState<string | null>(null);
    const [saved, setSaved] = useState(false);

    const trimmed = comment.trim();
    const unchanged = trimmed === initialComment.trim();

    async function handleSubmit(event: React.FormEvent): Promise<void> {
        event.preventDefault();
        setErrorMessage(null);
        setSaved(false);

        const accessToken = authenticatedSession?.accessToken;
        if (!accessToken) {
            setErrorMessage("Your session expired. Sign in again to save your comment.");
            return;
        }

        setSaving(true);
        const result = await reviewApi.updateComment(accessToken, reviewId, trimmed);
        setSaving(false);

        if (isReviewError(result)) {
            setErrorMessage(result.message);
            return;
        }

        setSaved(true);
        onSaved(result);
    }

    return (
        <form onSubmit={(event) => void handleSubmit(event)} className="mt-4">
            <label htmlFor="review-comment" className="block text-sm font-semibold text-stone-800">
                {initialComment ? "Edit your comment" : "Add a comment"}
            </label>
            <textarea
                id="review-comment"
                value={comment}
                rows={4}
                maxLength={MAX_COMMENT_LENGTH}
                disabled={saving}
                placeholder="What did you think of this product?"
                onChange={(event) => {
                    setComment(event.target.value);
                    setSaved(false);
                }}
                className="mt-2 w-full rounded-md border border-amber-200 bg-white px-3 py-2 text-sm text-stone-800 shadow-sm focus:border-amber-400 focus:outline-none focus:ring-2 focus:ring-amber-500/30 disabled:opacity-60"
            />

            <div className="mt-2 flex flex-wrap items-center justify-between gap-3">
                <span className="text-xs text-stone-500">
                    {comment.length}/{MAX_COMMENT_LENGTH}
                </span>
                <button
                    type="submit"
                    disabled={saving || unchanged}
                    className="rounded-md bg-stone-900 px-4 py-2 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700 disabled:opacity-50"
                >
                    {saving ? "Saving…" : initialComment ? "Update comment" : "Post comment"}
                </button>
            </div>

            {errorMessage && (
                <p className="mt-2 text-xs text-red-600" role="alert">
                    {errorMessage}
                </p>
            )}
            {saved && !errorMessage && (
                <p className="mt-2 text-xs text-emerald-700">Your comment was saved.</p>
            )}
        </form>
    );
}

export default ProductCommentForm;
