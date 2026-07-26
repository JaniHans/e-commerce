/**
 * Faceted catalog filters: search, brand, category, price range.
 * Draft edits stay local until FILTER is pressed.
 */
import type { CategoryResponse, FacetResponse } from "../../../product/types.ts";

export type CatalogFilterState = {
    q: string;
    brand: string;
    categoryId: string;
    minPrice: string;
    maxPrice: string;
};

type ProductFiltersProps = {
    filters: CatalogFilterState;
    categories: CategoryResponse[];
    facets: FacetResponse | null;
    onChange: (next: CatalogFilterState) => void;
    onApply: () => void;
    onClear: () => void;
    applyDisabled?: boolean;
};

/**
 * Keeps price inputs as non-negative integers (empty string allowed).
 */
function sanitizeIntegerPrice(raw: string): string {
    if (raw.trim() === "") {
        return "";
    }
    const parsed = Number(raw);
    if (!Number.isFinite(parsed) || parsed < 0) {
        return "";
    }
    return String(Math.floor(parsed));
}

/**
 * Renders filter controls for the product catalog.
 */
function ProductFilters({
    filters,
    categories,
    facets,
    onChange,
    onApply,
    onClear,
    applyDisabled = false,
}: ProductFiltersProps) {
    function update(partial: Partial<CatalogFilterState>): void {
        onChange({ ...filters, ...partial });
    }

    const brandOptions = facets?.brands ?? [];
    const categoryFacetCounts = new Map(
        (facets?.categories ?? []).map((entry) => [entry.value, entry.count]),
    );

    return (
        <aside className="rounded-md border border-amber-100 bg-white p-5 shadow-sm">
            <div className="flex items-center justify-between gap-2">
                <h2 className="text-sm font-semibold uppercase tracking-[0.14em] text-amber-700">
                    Filters
                </h2>
                <button
                    type="button"
                    onClick={onClear}
                    className="text-xs font-semibold text-stone-600 underline-offset-2 hover:underline"
                >
                    Clear
                </button>
            </div>

            <div className="mt-5 space-y-5">
                <label className="block text-sm text-stone-700">
                    <span className="font-semibold">Search</span>
                    <input
                        type="search"
                        value={filters.q}
                        onChange={(event) => update({ q: event.target.value })}
                        placeholder="Name or description"
                        className="mt-1.5 w-full rounded-md border border-amber-200 bg-[#fffdf7] px-3 py-2 text-sm text-stone-800 outline-none focus:border-amber-400 focus:ring-2 focus:ring-amber-500/30"
                    />
                </label>

                <label className="block text-sm text-stone-700">
                    <span className="font-semibold">Brand</span>
                    <select
                        value={filters.brand}
                        onChange={(event) => update({ brand: event.target.value })}
                        className="mt-1.5 w-full rounded-md border border-amber-200 bg-[#fffdf7] px-3 py-2 text-sm text-stone-800 outline-none focus:border-amber-400 focus:ring-2 focus:ring-amber-500/30"
                    >
                        <option value="">All brands</option>
                        {brandOptions.map((entry) => (
                            <option key={entry.value} value={entry.value}>
                                {entry.value} ({entry.count})
                            </option>
                        ))}
                    </select>
                </label>

                <label className="block text-sm text-stone-700">
                    <span className="font-semibold">Category</span>
                    <select
                        value={filters.categoryId}
                        onChange={(event) => update({ categoryId: event.target.value })}
                        className="mt-1.5 w-full rounded-md border border-amber-200 bg-[#fffdf7] px-3 py-2 text-sm text-stone-800 outline-none focus:border-amber-400 focus:ring-2 focus:ring-amber-500/30"
                    >
                        <option value="">All categories</option>
                        {categories.map((category) => {
                            const count = categoryFacetCounts.get(category.name);
                            return (
                                <option key={category.id} value={String(category.id)}>
                                    {category.name}
                                    {count !== undefined ? ` (${count})` : ""}
                                </option>
                            );
                        })}
                    </select>
                </label>

                <div className="grid grid-cols-2 gap-3">
                    <label className="block text-sm text-stone-700">
                        <span className="font-semibold">Min price</span>
                        <input
                            type="number"
                            min={0}
                            step={1}
                            value={filters.minPrice}
                            onChange={(event) =>
                                update({ minPrice: sanitizeIntegerPrice(event.target.value) })
                            }
                            placeholder="0"
                            className="mt-1.5 w-full rounded-md border border-amber-200 bg-[#fffdf7] px-3 py-2 text-sm text-stone-800 outline-none focus:border-amber-400 focus:ring-2 focus:ring-amber-500/30"
                        />
                    </label>
                    <label className="block text-sm text-stone-700">
                        <span className="font-semibold">Max price</span>
                        <input
                            type="number"
                            min={0}
                            step={1}
                            value={filters.maxPrice}
                            onChange={(event) =>
                                update({ maxPrice: sanitizeIntegerPrice(event.target.value) })
                            }
                            placeholder="—"
                            className="mt-1.5 w-full rounded-md border border-amber-200 bg-[#fffdf7] px-3 py-2 text-sm text-stone-800 outline-none focus:border-amber-400 focus:ring-2 focus:ring-amber-500/30"
                        />
                    </label>
                </div>

                <button
                    type="button"
                    onClick={onApply}
                    disabled={applyDisabled}
                    className={
                        applyDisabled
                            ? "w-full rounded-md bg-stone-300 px-3 py-2.5 text-sm font-semibold uppercase tracking-[0.12em] text-stone-500 cursor-not-allowed opacity-70"
                            : "w-full rounded-md bg-amber-700 px-3 py-2.5 text-sm font-semibold uppercase tracking-[0.12em] text-white hover:bg-amber-800 focus:outline-none focus:ring-2 focus:ring-amber-500/40"
                    }
                >
                    Filter
                </button>
            </div>
        </aside>
    );
}

export default ProductFilters;
