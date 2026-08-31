/**
 * Allow-listed sort dropdown for the public review list.
 */
import { REVIEW_SORT_VALUES, type ReviewSort } from "../../../review/types.ts";

const SORT_LABELS: Record<ReviewSort, string> = {
    helpful: "Most helpful",
    newest: "Newest",
    rating: "Highest rated",
};

type ProductReviewSortSelectProps = {
    value: ReviewSort;
    disabled?: boolean;
    onChange: (sort: ReviewSort) => void;
};

/**
 * Renders the review sort control with only backend-supported values.
 */
function ProductReviewSortSelect({ value, disabled = false, onChange }: ProductReviewSortSelectProps) {
    return (
        <label className="flex items-center gap-2 text-sm text-stone-700">
            <span className="font-semibold">Sort</span>
            <select
                value={value}
                disabled={disabled}
                onChange={(event) => {
                    const next = event.target.value as ReviewSort;
                    if (REVIEW_SORT_VALUES.includes(next)) {
                        onChange(next);
                    }
                }}
                className="rounded-md border border-amber-200 bg-white px-3 py-2 text-sm text-stone-800 shadow-sm focus:border-amber-400 focus:outline-none focus:ring-2 focus:ring-amber-500/30 disabled:opacity-60"
            >
                {REVIEW_SORT_VALUES.map((sort) => (
                    <option key={sort} value={sort}>
                        {SORT_LABELS[sort]}
                    </option>
                ))}
            </select>
        </label>
    );
}

export default ProductReviewSortSelect;
