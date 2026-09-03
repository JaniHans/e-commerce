/**
 * Public product catalog with faceted filters, sorting, and pagination.
 *
 * Applied filter state is mirrored in URL search params so links are shareable.
 * Sidebar draft edits apply only when FILTER is pressed.
 */
import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { useLocation, useSearchParams } from "react-router";
import NavBar from "../../components/NavBar.tsx";
import Footer from "../../components/Footer.tsx";
import { productApi } from "../../product/api.ts";
import {
    isProductError,
    PRODUCT_SORT_VALUES,
    type CategoryResponse,
    type FacetResponse,
    type ProductSort,
    type ProductSummaryResponse,
} from "../../product/types.ts";
import ProductCard from "./components/ProductCard.tsx";
import ProductFilters, { type CatalogFilterState } from "./components/ProductFilters.tsx";
import ProductPagination from "./components/ProductPagination.tsx";
import ProductSortSelect from "./components/ProductSortSelect.tsx";
import PageMeta from "../../seo/PageMeta.tsx";
import { ROUTE_META } from "../../seo/routeMeta.ts";

const DEFAULT_PAGE_SIZE = 20;
const FILTER_APPLY_COOLDOWN_MS = 5000;
const VIEW_STORAGE_KEY = "storefront-plp-view";

type CatalogView = "grid" | "list";

const EMPTY_FILTERS: CatalogFilterState = {
    q: "",
    brand: "",
    categoryId: "",
    minPrice: "",
    maxPrice: "",
};

/**
 * Parses catalog state from URL search params.
 */
function parseSearchParams(params: URLSearchParams): {
    filters: CatalogFilterState;
    sort: ProductSort;
    page: number;
} {
    const sortRaw = params.get("sort") ?? "relevance";
    const sort: ProductSort = PRODUCT_SORT_VALUES.includes(sortRaw as ProductSort)
        ? (sortRaw as ProductSort)
        : "relevance";
    const pageRaw = Number(params.get("page") ?? "0");
    const page = Number.isFinite(pageRaw) && pageRaw >= 0 ? Math.floor(pageRaw) : 0;

    return {
        filters: {
            q: params.get("q") ?? "",
            brand: params.get("brand") ?? "",
            categoryId: params.get("categoryId") ?? "",
            minPrice: params.get("minPrice") ?? "",
            maxPrice: params.get("maxPrice") ?? "",
        },
        sort,
        page,
    };
}

/**
 * Writes catalog state into URL search params (omitting defaults/empty values).
 */
function buildSearchParams(filters: CatalogFilterState, sort: ProductSort, page: number): URLSearchParams {
    const next = new URLSearchParams();
    if (filters.q.trim()) next.set("q", filters.q.trim());
    if (filters.brand.trim()) next.set("brand", filters.brand.trim());
    if (filters.categoryId.trim()) next.set("categoryId", filters.categoryId.trim());
    if (filters.minPrice.trim()) next.set("minPrice", filters.minPrice.trim());
    if (filters.maxPrice.trim()) next.set("maxPrice", filters.maxPrice.trim());
    if (sort !== "relevance") next.set("sort", sort);
    if (page > 0) next.set("page", String(page));
    return next;
}

function readStoredView(): CatalogView {
    try {
        const stored = window.localStorage.getItem(VIEW_STORAGE_KEY);
        return stored === "list" ? "list" : "grid";
    } catch {
        return "grid";
    }
}

/**
 * Renders the browsable product catalog page, also used at `/search`.
 */
function ProductCatalogPage() {
    const location = useLocation();
    const isSearch = location.pathname === "/search";
    const [searchParams, setSearchParams] = useSearchParams();
    const parsed = useMemo(() => parseSearchParams(searchParams), [searchParams]);
    const urlKey = searchParams.toString();
    const appliedFilters = parsed.filters;
    const sort = parsed.sort;
    const page = parsed.page;

    const [draft, setDraft] = useState({ filters: parsed.filters, urlKey });
    const draftFilters = draft.urlKey === urlKey ? draft.filters : parsed.filters;
    const [applyCooldownActive, setApplyCooldownActive] = useState(false);
    const cooldownTimerRef = useRef<number | null>(null);
    const [view, setView] = useState<CatalogView>(readStoredView);

    const [products, setProducts] = useState<ProductSummaryResponse[]>([]);
    const [facets, setFacets] = useState<FacetResponse | null>(null);
    const [categories, setCategories] = useState<CategoryResponse[]>([]);
    const [totalPages, setTotalPages] = useState(0);
    const [totalElements, setTotalElements] = useState(0);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);

    const selectedCategoryName = categories.find(
        (category) => String(category.id) === appliedFilters.categoryId,
    )?.name;
    const catalogTitle = isSearch
        ? appliedFilters.q.trim()
            ? `Search: ${appliedFilters.q.trim()}`
            : ROUTE_META.search.title
        : selectedCategoryName ?? ROUTE_META.catalog.title;
    const catalogDescription = isSearch ? ROUTE_META.search.description : ROUTE_META.catalog.description;

    useEffect(() => {
        return () => {
            if (cooldownTimerRef.current !== null) {
                window.clearTimeout(cooldownTimerRef.current);
            }
        };
    }, []);

    const syncUrl = useCallback(
        (nextFilters: CatalogFilterState, nextSort: ProductSort, nextPage: number) => {
            setSearchParams(buildSearchParams(nextFilters, nextSort, nextPage), { replace: true });
        },
        [setSearchParams],
    );

    function startApplyCooldown(): void {
        if (cooldownTimerRef.current !== null) {
            window.clearTimeout(cooldownTimerRef.current);
        }
        setApplyCooldownActive(true);
        cooldownTimerRef.current = window.setTimeout(() => {
            setApplyCooldownActive(false);
            cooldownTimerRef.current = null;
        }, FILTER_APPLY_COOLDOWN_MS);
    }

    function handleFiltersChange(next: CatalogFilterState): void {
        setDraft({ filters: next, urlKey });
    }

    function handleApplyFilters(): void {
        if (applyCooldownActive) {
            return;
        }
        syncUrl(draftFilters, sort, 0);
        startApplyCooldown();
    }

    function handleClearFilters(): void {
        syncUrl(EMPTY_FILTERS, sort, 0);
    }

    function handleSortChange(nextSort: ProductSort): void {
        syncUrl(appliedFilters, nextSort, 0);
    }

    function handlePageChange(nextPage: number): void {
        syncUrl(appliedFilters, sort, nextPage);
    }

    function handleViewChange(nextView: CatalogView): void {
        setView(nextView);
        try {
            window.localStorage.setItem(VIEW_STORAGE_KEY, nextView);
        } catch {
            // Private mode can reject localStorage; the toggle still works for this visit.
        }
    }

    useEffect(() => {
        let cancelled = false;

        async function loadCategories(): Promise<void> {
            const result = await productApi.listCategories();
            if (cancelled || isProductError(result)) {
                return;
            }
            setCategories(result);
        }

        void loadCategories();
        return () => {
            cancelled = true;
        };
    }, []);

    useEffect(() => {
        let cancelled = false;

        async function loadCatalog(): Promise<void> {
            setLoading(true);
            setError(null);

            const categoryId = appliedFilters.categoryId.trim()
                ? Number(appliedFilters.categoryId)
                : undefined;
            const minPrice = appliedFilters.minPrice.trim()
                ? Number(appliedFilters.minPrice)
                : undefined;
            const maxPrice = appliedFilters.maxPrice.trim()
                ? Number(appliedFilters.maxPrice)
                : undefined;

            const listParams = {
                q: appliedFilters.q.trim() || undefined,
                brand: appliedFilters.brand.trim() || undefined,
                categoryId: Number.isFinite(categoryId) ? categoryId : undefined,
                minPrice: Number.isFinite(minPrice) ? minPrice : undefined,
                maxPrice: Number.isFinite(maxPrice) ? maxPrice : undefined,
                sort,
                page,
                size: DEFAULT_PAGE_SIZE,
            };

            const [listResult, facetsResult] = await Promise.all([
                productApi.listProducts(listParams),
                productApi.getFacets({
                    q: listParams.q,
                    brand: listParams.brand,
                    categoryId: listParams.categoryId,
                    minPrice: listParams.minPrice,
                    maxPrice: listParams.maxPrice,
                }),
            ]);

            if (cancelled) {
                return;
            }

            if (isProductError(listResult)) {
                setError(listResult.message);
                setProducts([]);
                setTotalPages(0);
                setTotalElements(0);
            } else {
                setProducts(listResult.content);
                setTotalPages(listResult.totalPages);
                setTotalElements(listResult.totalElements);
            }

            if (!isProductError(facetsResult)) {
                setFacets(facetsResult);
            }

            setLoading(false);
        }

        void loadCatalog();
        return () => {
            cancelled = true;
        };
    }, [
        appliedFilters.q,
        appliedFilters.brand,
        appliedFilters.categoryId,
        appliedFilters.minPrice,
        appliedFilters.maxPrice,
        sort,
        page,
    ]);

    return (
        <div className="min-h-screen bg-stone-50 text-stone-900">
            <PageMeta title={catalogTitle} description={catalogDescription} />
            <NavBar />
            <main className="mx-auto max-w-7xl px-4 py-10 sm:px-6 lg:px-8">
                <header className="mb-8">
                    <p className="text-sm font-semibold uppercase tracking-[0.18em] text-amber-700">
                        {isSearch ? "Search" : "Catalog"}
                    </p>
                    <h1 className="mt-1 text-3xl font-semibold text-stone-950">
                        {isSearch ? "Search results" : selectedCategoryName ?? "Products"}
                    </h1>
                    <p className="mt-2 max-w-2xl text-sm text-stone-600">
                        {isSearch
                            ? appliedFilters.q
                                ? `Results for “${appliedFilters.q}”. Filter, sort, and page through matches.`
                                : "Enter a query to search the catalog. Filter, sort, and pagination stay on this page."
                            : "Browse by category, brand, and price. Refine results with faceted filters and sorting."}
                    </p>
                </header>

                <div className="grid gap-8 lg:grid-cols-[260px_1fr]">
                    <ProductFilters
                        filters={draftFilters}
                        categories={categories}
                        facets={facets}
                        onChange={handleFiltersChange}
                        onApply={handleApplyFilters}
                        onClear={handleClearFilters}
                        applyDisabled={applyCooldownActive}
                    />

                    <section className="space-y-6">
                        <div className="flex flex-wrap items-center justify-between gap-3">
                            <p className="text-sm text-stone-600">
                                {loading ? "Loading…" : `${totalElements} result${totalElements === 1 ? "" : "s"}`}
                            </p>
                            <div className="flex flex-wrap items-center gap-3">
                                <div className="inline-flex rounded-md border border-amber-200 bg-white p-1">
                                    <button
                                        type="button"
                                        onClick={() => handleViewChange("grid")}
                                        aria-pressed={view === "grid"}
                                        className={`rounded px-3 py-1.5 text-xs font-semibold ${
                                            view === "grid"
                                                ? "bg-stone-900 text-white"
                                                : "text-stone-700 hover:bg-amber-50"
                                        }`}
                                    >
                                        Grid
                                    </button>
                                    <button
                                        type="button"
                                        onClick={() => handleViewChange("list")}
                                        aria-pressed={view === "list"}
                                        className={`rounded px-3 py-1.5 text-xs font-semibold ${
                                            view === "list"
                                                ? "bg-stone-900 text-white"
                                                : "text-stone-700 hover:bg-amber-50"
                                        }`}
                                    >
                                        List
                                    </button>
                                </div>
                                <ProductSortSelect value={sort} onChange={handleSortChange} />
                            </div>
                        </div>

                        {error && (
                            <div className="rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
                                {error}
                            </div>
                        )}

                        {!loading && !error && products.length === 0 && (
                            <div className="rounded-md border border-amber-100 bg-white px-6 py-12 text-center shadow-sm">
                                <p className="text-base font-semibold text-stone-900">No products found</p>
                                <p className="mt-2 text-sm text-stone-600">
                                    Try clearing filters or broadening your search.
                                </p>
                            </div>
                        )}

                        {products.length > 0 && (
                            <div
                                className={
                                    view === "list"
                                        ? "space-y-4"
                                        : "grid gap-5 sm:grid-cols-2 xl:grid-cols-3"
                                }
                            >
                                {products.map((product) => (
                                    <ProductCard
                                        key={productIdKey(product.id)}
                                        product={product}
                                        variant={view}
                                    />
                                ))}
                            </div>
                        )}

                        <ProductPagination
                            page={page}
                            totalPages={totalPages}
                            totalElements={totalElements}
                            onPageChange={handlePageChange}
                        />
                    </section>
                </div>
            </main>
            <Footer />
        </div>
    );
}

function productIdKey(id: string | number): string {
    return String(id);
}

export default ProductCatalogPage;
