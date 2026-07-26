/**
 * Allow-listed product sort dropdown.
 */
import type { ProductSort } from "../../../product/types.ts";
import { PRODUCT_SORT_VALUES } from "../../../product/types.ts";

const SORT_LABELS: Record<ProductSort, string> = {
    relevance: "Relevance",
    price_asc: "Price: low to high",
    price_desc: "Price: high to low",
    rating: "Rating",
};

type ProductSortSelectProps = {
    value: ProductSort;
    onChange: (sort: ProductSort) => void;
};

/**
 * Renders the catalog sort control with only backend-supported values.
 */
function ProductSortSelect({ value, onChange }: ProductSortSelectProps) {
    return (
        <label className="flex items-center gap-2 text-sm text-stone-700">
            <span className="font-semibold">Sort</span>
            <select
                value={value}
                onChange={(event) => {
                    const next = event.target.value as ProductSort;
                    if (PRODUCT_SORT_VALUES.includes(next)) {
                        onChange(next);
                    }
                }}
                className="rounded-md border border-amber-200 bg-white px-3 py-2 text-sm text-stone-800 shadow-sm focus:border-amber-400 focus:outline-none focus:ring-2 focus:ring-amber-500/30"
            >
                {PRODUCT_SORT_VALUES.map((sort) => (
                    <option key={sort} value={sort}>
                        {SORT_LABELS[sort]}
                    </option>
                ))}
            </select>
        </label>
    );
}

export default ProductSortSelect;
