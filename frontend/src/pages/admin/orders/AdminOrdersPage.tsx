/**
 * Admin list of all customer orders. Default order is unprocessed first.
 */
import { useCallback, useEffect, useMemo, useState } from "react";
import { Link, useSearchParams } from "react-router";
import NavBar from "../../../components/NavBar.tsx";
import Footer from "../../../components/Footer.tsx";
import { useAuth } from "../../../context/useAuth.ts";
import { adminOrderApi } from "../../../admin/orders/api.ts";
import {
    isAdminOrderError,
    type AdminOrderSummary,
    ADMIN_ORDER_STATUS_VALUES,
} from "../../../admin/orders/types.ts";
import { isOrderStatus, type OrderStatus } from "../../../order/types.ts";

const DEFAULT_PAGE_SIZE = 20;

const STATUS_LABELS: Record<string, string> = {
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
    from: string;
    to: string;
    page: number;
} {
    const statusRaw = params.get("status") ?? "";
    const status: OrderStatus | "" = isOrderStatus(statusRaw) ? statusRaw : "";
    const from = params.get("from") ?? "";
    const to = params.get("to") ?? "";
    const pageRaw = Number(params.get("page") ?? "0");
    const page = Number.isFinite(pageRaw) && pageRaw >= 0 ? Math.floor(pageRaw) : 0;
    return { status, from, to, page };
}

function buildSearchParams(status: OrderStatus | "", from: string, to: string, page: number): URLSearchParams {
    const next = new URLSearchParams();
    if (status) {
        next.set("status", status);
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
 * Renders the admin customer-order list.
 */
function AdminOrdersPage() {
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
    const [page, setPage] = useState(parsed.page);
    const [orders, setOrders] = useState<AdminOrderSummary[]>([]);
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
        setPage(next.page);
    }, [searchParams]);

    const syncUrl = useCallback(
        (nextStatus: OrderStatus | "", nextFrom: string, nextTo: string, nextPage: number) => {
            setSearchParams(buildSearchParams(nextStatus, nextFrom, nextTo, nextPage), { replace: true });
        },
        [setSearchParams],
    );

    function handleApplyFilters(): void {
        setAppliedStatus(draftStatus);
        setAppliedFrom(draftFrom);
        setAppliedTo(draftTo);
        setPage(0);
        syncUrl(draftStatus, draftFrom, draftTo, 0);
    }

    function handleClearFilters(): void {
        setDraftStatus("");
        setAppliedStatus("");
        setDraftFrom("");
        setDraftTo("");
        setAppliedFrom("");
        setAppliedTo("");
        setPage(0);
        syncUrl("", "", "", 0);
    }

    useEffect(() => {
        if (!accessToken) {
            return;
        }
        let cancelled = false;

        async function loadOrders(): Promise<void> {
            setLoading(true);
            setError(null);
            const result = await adminOrderApi.listOrders(accessToken, {
                status: appliedStatus || undefined,
                from: appliedFrom || undefined,
                to: appliedTo || undefined,
                page,
                size: DEFAULT_PAGE_SIZE,
            });
            if (cancelled) {
                return;
            }
            if (isAdminOrderError(result)) {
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
    }, [accessToken, appliedStatus, appliedFrom, appliedTo, page]);

    return (
        <div className="min-h-screen bg-[#fffaf0] text-stone-900">
            <NavBar />
            <main className="mx-auto max-w-7xl px-4 py-10 sm:px-6 lg:px-8">
                <p className="text-sm font-semibold uppercase tracking-[0.18em] text-amber-700">Admin</p>
                <h1 className="mt-1 text-3xl font-semibold text-stone-950">Customer orders</h1>
                <p className="mt-2 max-w-2xl text-sm text-stone-600">
                    Unprocessed orders (pending payment and paid, not shipped) are listed first.
                </p>

                <div className="mt-8 grid gap-8 lg:grid-cols-[260px_1fr]">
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
                                {ADMIN_ORDER_STATUS_VALUES.map((value) => (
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
                                className="mt-1 w-full rounded-md border border-amber-200 bg-white px-3 py-2 text-sm text-stone-800 shadow-sm"
                            />
                        </label>
                        <label className="mt-5 block text-sm text-stone-700">
                            <span className="font-semibold">To</span>
                            <input
                                type="date"
                                value={draftTo}
                                onChange={(event) => setDraftTo(event.target.value)}
                                className="mt-1 w-full rounded-md border border-amber-200 bg-white px-3 py-2 text-sm text-stone-800 shadow-sm"
                            />
                        </label>
                        <button
                            type="button"
                            onClick={handleApplyFilters}
                            className="mt-5 w-full rounded-md bg-stone-900 px-4 py-2 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700"
                        >
                            Apply
                        </button>
                    </aside>

                    <section>
                        <p className="mb-4 text-sm text-stone-600">
                            {loading ? "Loading…" : `${totalItems} order${totalItems === 1 ? "" : "s"}`}
                        </p>
                        {error && (
                            <div className="mb-4 rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
                                {error}
                            </div>
                        )}
                        {!loading && !error && orders.length === 0 && (
                            <p className="rounded-md border border-amber-100 bg-white px-6 py-12 text-center text-sm text-stone-600">
                                No customer orders match these filters.
                            </p>
                        )}
                        {orders.length > 0 && (
                            <div className="overflow-x-auto rounded-md border border-amber-100 bg-white shadow-sm">
                                <table className="min-w-full text-left text-sm">
                                    <thead className="bg-[#fffdf7] text-xs uppercase tracking-wide text-stone-500">
                                        <tr>
                                            <th className="px-4 py-3">Order</th>
                                            <th className="px-4 py-3">Customer</th>
                                            <th className="px-4 py-3">Status</th>
                                            <th className="px-4 py-3">Placed</th>
                                            <th className="px-4 py-3">Total</th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        {orders.map((order) => (
                                            <tr key={order.id} className="border-t border-amber-100">
                                                <td className="px-4 py-3">
                                                    <Link
                                                        to={`/admin/orders/${order.id}`}
                                                        className="font-semibold text-amber-800 underline-offset-2 hover:underline"
                                                    >
                                                        {order.id}
                                                    </Link>
                                                </td>
                                                <td className="px-4 py-3">
                                                    <p>{order.customerName || "—"}</p>
                                                    <p className="text-xs text-stone-500">
                                                        {order.customerEmail}
                                                        {order.guest ? " · Guest" : ""}
                                                    </p>
                                                </td>
                                                <td className="px-4 py-3 capitalize">{order.status}</td>
                                                <td className="px-4 py-3">
                                                    {new Date(order.createdAt).toLocaleString()}
                                                </td>
                                                <td className="px-4 py-3">{money(order.total)}</td>
                                            </tr>
                                        ))}
                                    </tbody>
                                </table>
                            </div>
                        )}
                        {totalPages > 1 && (
                            <div className="mt-4 flex justify-between gap-3">
                                <button
                                    type="button"
                                    disabled={page <= 0}
                                    onClick={() => {
                                        const nextPage = page - 1;
                                        setPage(nextPage);
                                        syncUrl(appliedStatus, appliedFrom, appliedTo, nextPage);
                                    }}
                                    className="rounded-md border border-amber-200 bg-white px-4 py-2 text-sm font-semibold disabled:text-stone-400"
                                >
                                    Previous
                                </button>
                                <button
                                    type="button"
                                    disabled={page + 1 >= totalPages}
                                    onClick={() => {
                                        const nextPage = page + 1;
                                        setPage(nextPage);
                                        syncUrl(appliedStatus, appliedFrom, appliedTo, nextPage);
                                    }}
                                    className="rounded-md border border-amber-200 bg-white px-4 py-2 text-sm font-semibold disabled:text-stone-400"
                                >
                                    Next
                                </button>
                            </div>
                        )}
                    </section>
                </div>
            </main>
            <Footer />
        </div>
    );
}

export default AdminOrdersPage;
