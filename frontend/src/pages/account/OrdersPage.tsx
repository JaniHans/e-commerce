/**
 * Authenticated order history with status filter, sort, and pagination.
 *
 * Applied status is mirrored in URL search params. Sort and page apply immediately;
 * status applies when FILTER is pressed.
 */
import { useCallback, useEffect, useMemo, useState } from "react";
import { Link, useSearchParams } from "react-router";
import NavBar from "../../components/NavBar.tsx";
import Footer from "../../components/Footer.tsx";
import { useAuth } from "../../context/useAuth.ts";
import { orderApi } from "../../order/api.ts";
import {
    DEFAULT_ORDER_SORT,
    isOrderError,
    isOrderSort,
    isOrderStatus,
    ORDER_SORT_VALUES,
    ORDER_STATUS_VALUES,
    type Order,
    type OrderSort,
    type OrderStatus,
} from "../../order/types.ts";

const DEFAULT_PAGE_SIZE = 20;

const SORT_LABELS: Record<OrderSort, string> = {
    date_desc: "Newest first",
    date_asc: "Oldest first",
    status_asc: "Status A–Z",
    status_desc: "Status Z–A",
};

const STATUS_LABELS: Record<OrderStatus, string> = {
    pending: "Pending",
    paid: "Paid",
    shipped: "Shipped",
    delivered: "Delivered",
    cancelled: "Cancelled",
};

function money(amount: number): string {
    return new Intl.NumberFormat("en-US", { style: "currency", currency: "EUR" }).format(amount);
}

function parseSearchParams(params: URLSearchParams): {
    status: OrderStatus | "";
    sort: OrderSort;
    from: string;
    to: string;
    page: number;
} {
    const statusRaw = params.get("status") ?? "";
    const status: OrderStatus | "" = isOrderStatus(statusRaw) ? statusRaw : "";
    const sortRaw = params.get("sort") ?? DEFAULT_ORDER_SORT;
    const sort: OrderSort = isOrderSort(sortRaw) ? sortRaw : DEFAULT_ORDER_SORT;
    const from = params.get("from") ?? "";
    const to = params.get("to") ?? "";
    const pageRaw = Number(params.get("page") ?? "0");
    const page = Number.isFinite(pageRaw) && pageRaw >= 0 ? Math.floor(pageRaw) : 0;
    return { status, sort, from, to, page };
}

function buildSearchParams(
    status: OrderStatus | "",
    sort: OrderSort,
    from: string,
    to: string,
    page: number,
): URLSearchParams {
    const next = new URLSearchParams();
    if (status) {
        next.set("status", status);
    }
    if (sort !== DEFAULT_ORDER_SORT) {
        next.set("sort", sort);
    }
    if (from) {
        next.set("from", from);
    }
    if (to) {
        next.set("to", to);
    }
    if (page > 0) {
        next.set("page", String(page));
    }
    return next;
}

/**
 * Renders the signed-in user's order list.
 */
function OrdersPage() {
    const [searchParams, setSearchParams] = useSearchParams();
    const { authenticatedSession } = useAuth();
    const accessToken = authenticatedSession?.accessToken ?? "";
    const parsed = useMemo(() => parseSearchParams(searchParams), [searchParams]);

    const [draftStatus, setDraftStatus] = useState<OrderStatus | "">(parsed.status);
    const [appliedStatus, setAppliedStatus] = useState<OrderStatus | "">(parsed.status);
    const [draftFrom, setDraftFrom] = useState(parsed.from);
    const [draftTo, setDraftTo] = useState(parsed.to);
    const [appliedFrom, setAppliedFrom] = useState(parsed.from);
    const [appliedTo, setAppliedTo] = useState(parsed.to);
    const [sort, setSort] = useState<OrderSort>(parsed.sort);
    const [page, setPage] = useState(parsed.page);
    const [orders, setOrders] = useState<Order[]>([]);
    const [totalPages, setTotalPages] = useState(0);
    const [totalItems, setTotalItems] = useState(0);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);

    useEffect(() => {
        const next = parseSearchParams(searchParams);
        setDraftStatus(next.status);
        setAppliedStatus(next.status);
        setDraftFrom(next.from);
        setDraftTo(next.to);
        setAppliedFrom(next.from);
        setAppliedTo(next.to);
        setSort(next.sort);
        setPage(next.page);
    }, [searchParams]);

    const syncUrl = useCallback(
        (nextStatus: OrderStatus | "", nextSort: OrderSort, nextFrom: string, nextTo: string, nextPage: number) => {
            setSearchParams(buildSearchParams(nextStatus, nextSort, nextFrom, nextTo, nextPage), { replace: true });
        },
        [setSearchParams],
    );

    function handleApplyFilters(): void {
        setAppliedStatus(draftStatus);
        setAppliedFrom(draftFrom);
        setAppliedTo(draftTo);
        setPage(0);
        syncUrl(draftStatus, sort, draftFrom, draftTo, 0);
    }

    function handleClearFilters(): void {
        setDraftStatus("");
        setAppliedStatus("");
        setDraftFrom("");
        setDraftTo("");
        setAppliedFrom("");
        setAppliedTo("");
        setPage(0);
        syncUrl("", sort, "", "", 0);
    }

    function handleSortChange(nextSort: OrderSort): void {
        setSort(nextSort);
        setPage(0);
        syncUrl(appliedStatus, nextSort, appliedFrom, appliedTo, 0);
    }

    function handlePageChange(nextPage: number): void {
        setPage(nextPage);
        syncUrl(appliedStatus, sort, appliedFrom, appliedTo, nextPage);
    }

    useEffect(() => {
        if (!accessToken) {
            return;
        }
        let cancelled = false;

        async function loadOrders(): Promise<void> {
            setLoading(true);
            setError(null);
            const result = await orderApi.listOrders(accessToken, {
                status: appliedStatus || undefined,
                sort,
                from: appliedFrom || undefined,
                to: appliedTo || undefined,
                page,
                size: DEFAULT_PAGE_SIZE,
            });
            if (cancelled) {
                return;
            }
            if (isOrderError(result)) {
                setError(result.message);
                setOrders([]);
                setTotalPages(0);
                setTotalItems(0);
            } else {
                setOrders(result.items);
                setTotalPages(result.totalPages);
                setTotalItems(result.totalItems);
            }
            setLoading(false);
        }

        void loadOrders();
        return () => {
            cancelled = true;
        };
    }, [accessToken, appliedStatus, appliedFrom, appliedTo, sort, page]);

    return (
        <div className="min-h-screen bg-[#fffaf0] text-stone-900">
            <NavBar />
            <main className="mx-auto max-w-7xl px-4 py-10 sm:px-6 lg:px-8">
                <header className="mb-8">
                    <p className="text-sm font-semibold uppercase tracking-[0.18em] text-amber-700">
                        Account
                    </p>
                    <h1 className="mt-1 text-3xl font-semibold text-stone-950">Orders</h1>
                    <p className="mt-2 max-w-2xl text-sm text-stone-600">
                        Filter by status and date, and sort by date or status. Only signed-in orders appear here.
                    </p>
                </header>

                <div className="grid gap-8 lg:grid-cols-[260px_1fr]">
                    <aside className="h-fit rounded-md border border-amber-100 bg-white p-5 shadow-sm">
                        <div className="flex items-center justify-between gap-2">
                            <h2 className="text-sm font-semibold uppercase tracking-[0.14em] text-amber-700">
                                Filters
                            </h2>
                            <button
                                type="button"
                                onClick={handleClearFilters}
                                className="text-xs font-semibold text-stone-600 underline-offset-2 hover:underline"
                            >
                                Clear
                            </button>
                        </div>
                        <label className="mt-5 block text-sm text-stone-700">
                            <span className="font-semibold">Status</span>
                            <select
                                value={draftStatus}
                                onChange={(event) => {
                                    const next = event.target.value;
                                    setDraftStatus(isOrderStatus(next) ? next : "");
                                }}
                                className="mt-1 w-full rounded-md border border-amber-200 bg-white px-3 py-2 text-sm text-stone-800 shadow-sm focus:border-amber-400 focus:outline-none focus:ring-2 focus:ring-amber-500/30"
                            >
                                <option value="">All statuses</option>
                                {ORDER_STATUS_VALUES.map((value) => (
                                    <option key={value} value={value}>
                                        {STATUS_LABELS[value]}
                                    </option>
                                ))}
                            </select>
                        </label>
                        <label className="mt-5 block text-sm text-stone-700">
                            <span className="font-semibold">From</span>
                            <input
                                type="date"
                                value={draftFrom}
                                onChange={(event) => setDraftFrom(event.target.value)}
                                className="mt-1 w-full rounded-md border border-amber-200 bg-white px-3 py-2 text-sm text-stone-800 shadow-sm focus:border-amber-400 focus:outline-none focus:ring-2 focus:ring-amber-500/30"
                            />
                        </label>
                        <label className="mt-5 block text-sm text-stone-700">
                            <span className="font-semibold">To</span>
                            <input
                                type="date"
                                value={draftTo}
                                onChange={(event) => setDraftTo(event.target.value)}
                                className="mt-1 w-full rounded-md border border-amber-200 bg-white px-3 py-2 text-sm text-stone-800 shadow-sm focus:border-amber-400 focus:outline-none focus:ring-2 focus:ring-amber-500/30"
                            />
                        </label>
                        <p className="mt-2 text-xs text-stone-500">
                            Unprocessed orders are pending payment or paid and not yet shipped.
                        </p>
                        <button
                            type="button"
                            onClick={handleApplyFilters}
                            className="mt-5 w-full rounded-md bg-stone-900 px-4 py-2 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700"
                        >
                            Apply
                        </button>
                    </aside>

                    <section className="space-y-6">
                        <div className="flex flex-wrap items-center justify-between gap-3">
                            <p className="text-sm text-stone-600">
                                {loading ? "Loading…" : `${totalItems} order${totalItems === 1 ? "" : "s"}`}
                            </p>
                            <label className="flex items-center gap-2 text-sm text-stone-700">
                                <span className="font-semibold">Sort</span>
                                <select
                                    value={sort}
                                    onChange={(event) => {
                                        const next = event.target.value;
                                        if (isOrderSort(next)) {
                                            handleSortChange(next);
                                        }
                                    }}
                                    className="rounded-md border border-amber-200 bg-white px-3 py-2 text-sm text-stone-800 shadow-sm focus:border-amber-400 focus:outline-none focus:ring-2 focus:ring-amber-500/30"
                                >
                                    {ORDER_SORT_VALUES.map((value) => (
                                        <option key={value} value={value}>
                                            {SORT_LABELS[value]}
                                        </option>
                                    ))}
                                </select>
                            </label>
                        </div>

                        {error && (
                            <div className="rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
                                {error}
                            </div>
                        )}

                        {!loading && !error && orders.length === 0 && (
                            <div className="rounded-md border border-amber-100 bg-white px-6 py-12 text-center shadow-sm">
                                <p className="text-base font-semibold text-stone-900">No orders found</p>
                                <p className="mt-2 text-sm text-stone-600">
                                    Placed orders for this account will show up here.
                                </p>
                            </div>
                        )}

                        {orders.length > 0 && (
                            <ul className="space-y-4">
                                {orders.map((order) => (
                                    <li key={order.id}>
                                        <Link
                                            to={`/account/orders/${order.id}`}
                                            className="block rounded-md border border-amber-100 bg-white p-5 shadow-sm transition hover:border-amber-300"
                                        >
                                            <div className="flex flex-wrap items-center justify-between gap-2">
                                                <p className="text-sm font-semibold text-stone-950">
                                                    Order {order.id}
                                                </p>
                                                <span className="rounded-full bg-amber-100 px-2 py-0.5 text-[10px] font-semibold uppercase tracking-wide text-amber-800">
                                                    {order.status}
                                                </span>
                                            </div>
                                            <p className="mt-2 text-sm text-stone-600">
                                                {new Date(order.createdAt).toLocaleString()} · {money(order.total)}
                                            </p>
                                            <p className="mt-1 text-sm text-stone-500">
                                                {order.items.length} item{order.items.length === 1 ? "" : "s"}
                                                {order.cancellable ? " · Cancellable" : ""}
                                            </p>
                                        </Link>
                                    </li>
                                ))}
                            </ul>
                        )}

                        {totalPages > 1 && (
                            <div className="flex flex-wrap items-center justify-between gap-3">
                                <p className="text-sm text-stone-500">
                                    Page {page + 1} of {totalPages}
                                </p>
                                <div className="flex gap-2">
                                    <button
                                        type="button"
                                        disabled={page <= 0}
                                        onClick={() => handlePageChange(page - 1)}
                                        className="rounded-md border border-amber-200 bg-white px-4 py-2 text-sm font-semibold text-stone-800 transition hover:bg-amber-50 disabled:cursor-not-allowed disabled:text-stone-400"
                                    >
                                        Previous
                                    </button>
                                    <button
                                        type="button"
                                        disabled={page + 1 >= totalPages}
                                        onClick={() => handlePageChange(page + 1)}
                                        className="rounded-md border border-amber-200 bg-white px-4 py-2 text-sm font-semibold text-stone-800 transition hover:bg-amber-50 disabled:cursor-not-allowed disabled:text-stone-400"
                                    >
                                        Next
                                    </button>
                                </div>
                            </div>
                        )}
                    </section>
                </div>
            </main>
            <Footer />
        </div>
    );
}

export default OrdersPage;
