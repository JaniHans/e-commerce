/**
 * Loading, error, empty, and populated states for the public review list.
 */
import type { ReviewSummaryResponse } from "../../../review/types.ts";
import ProductReviewItem from "./ProductReviewItem.tsx";

type ProductReviewListProps = {
    reviews: ReviewSummaryResponse[];
    loading: boolean;
    errorMessage: string | null;
    canVote: boolean;
    onToggleHelpful: (review: ReviewSummaryResponse) => void;
};

/**
 * Renders one page of reviews.
 */
function ProductReviewList({
    reviews,
    loading,
    errorMessage,
    canVote,
    onToggleHelpful,
}: ProductReviewListProps) {
    if (loading) {
        return <p className="py-6 text-sm text-stone-600">Loading reviews…</p>;
    }

    if (errorMessage) {
        return (
            <div className="my-4 rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800" role="alert">
                {errorMessage}
            </div>
        );
    }

    if (reviews.length === 0) {
        return (
            <p className="py-6 text-sm text-stone-600">
                No reviews yet. Buy this product to be the first to review it.
            </p>
        );
    }

    return (
        <div>
            {reviews.map((review) => (
                <ProductReviewItem
                    key={review.id}
                    review={review}
                    canVote={canVote}
                    onToggleHelpful={onToggleHelpful}
                />
            ))}
        </div>
    );
}

export default ProductReviewList;
