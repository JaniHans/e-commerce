/**
 * Zero-based pagination controls for the product catalog.
 */
type ProductPaginationProps = {
    page: number;
    totalPages: number;
    totalElements: number;
    onPageChange: (page: number) => void;
};

/**
 * Renders previous/next controls when more than one page exists.
 */
function ProductPagination({ page, totalPages, totalElements, onPageChange }: ProductPaginationProps) {
    if (totalPages <= 1) {
        return (
            <p className="text-center text-sm text-stone-500">
                {totalElements} product{totalElements === 1 ? "" : "s"}
            </p>
        );
    }

    const canPrev = page > 0;
    const canNext = page + 1 < totalPages;

    return (
        <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-sm text-stone-500">
                Page {page + 1} of {totalPages} · {totalElements} products
            </p>
            <div className="flex gap-2">
                <button
                    type="button"
                    disabled={!canPrev}
                    onClick={() => onPageChange(page - 1)}
                    className="rounded-md border border-amber-200 bg-white px-4 py-2 text-sm font-semibold text-stone-800 transition hover:bg-amber-50 disabled:cursor-not-allowed disabled:text-stone-400"
                >
                    Previous
                </button>
                <button
                    type="button"
                    disabled={!canNext}
                    onClick={() => onPageChange(page + 1)}
                    className="rounded-md border border-amber-200 bg-white px-4 py-2 text-sm font-semibold text-stone-800 transition hover:bg-amber-50 disabled:cursor-not-allowed disabled:text-stone-400"
                >
                    Next
                </button>
            </div>
        </div>
    );
}

export default ProductPagination;
