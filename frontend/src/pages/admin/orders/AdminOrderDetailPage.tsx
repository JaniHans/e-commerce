/**
 * Admin order fulfilment: contact, timeline, ship/deliver, refund.
 */
import { useEffect, useState } from "react";
import { Link, useParams } from "react-router";
import NavBar from "../../../components/NavBar.tsx";
import Footer from "../../../components/Footer.tsx";
import PageMeta from "../../../seo/PageMeta.tsx";
import { ROUTE_META } from "../../../seo/routeMeta.ts";
import { useAuth } from "../../../context/useAuth.ts";
import { adminOrderApi } from "../../../admin/orders/api.ts";
import {
    DELIVERY_WINDOWS,
    isAdminOrderError,
    isDeliveryWindow,
    type AdminOrderDetail,
    type AdminOrderResult,
    type DeliveryWindow,
} from "../../../admin/orders/types.ts";

function money(amount: number): string {
    return new Intl.NumberFormat("en-US", { style: "currency", currency: "EUR" }).format(amount);
}

/**
 * Renders one customer order for admin fulfilment.
 */
function AdminOrderDetailPage() {
    const { orderId } = useParams<{ orderId: string }>();
    const { authenticatedSession } = useAuth();
    const accessToken = authenticatedSession?.accessToken ?? "";

    const [order, setOrder] = useState<AdminOrderDetail | null>(null);
    const [tracking, setTracking] = useState("");
    const [deliveryWindow, setDeliveryWindow] = useState<DeliveryWindow | "">("");
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);
    const [actionError, setActionError] = useState<string | null>(null);
    const [busy, setBusy] = useState(false);

    useEffect(() => {
        if (!accessToken || !orderId) {
            return;
        }
        let cancelled = false;

        async function load(): Promise<void> {
            const result = await adminOrderApi.getOrder(accessToken, orderId as string);
            if (cancelled) {
                return;
            }
            if (isAdminOrderError(result)) {
                setError(result.code === 404 ? "Order not found" : result.message);
                setOrder(null);
            } else {
                setOrder(result);
                setTracking(result.trackingNumber ?? "");
            }
            setLoading(false);
        }

        void load();
        return () => {
            cancelled = true;
        };
    }, [accessToken, orderId]);

    async function runAction(action: () => Promise<AdminOrderResult>): Promise<void> {
        if (!accessToken || !orderId || busy) {
            return;
        }
        setBusy(true);
        setActionError(null);
        const result = await action();
        setBusy(false);
        if (isAdminOrderError(result)) {
            setActionError(result.message);
            return;
        }
        setOrder(result);
        setTracking(result.trackingNumber ?? "");
    }

    const address = order?.shippingAddress;

    return (
        <div className="min-h-screen bg-[#fffaf0] text-stone-900">
            <PageMeta title={ROUTE_META.adminOrderDetail.title} description={ROUTE_META.adminOrderDetail.description} />
            <NavBar />
            <main className="mx-auto max-w-3xl px-4 py-10 sm:px-6 lg:px-8">
                <Link
                    to="/admin/orders"
                    className="text-sm font-semibold text-amber-800 underline-offset-2 hover:underline"
                >
                    ← Back to customer orders
                </Link>
                <h1 className="mt-4 text-3xl font-semibold text-stone-950">Customer order</h1>
                {loading && <p className="mt-10 text-sm text-stone-600">Loading order…</p>}
                {error && (
                    <div className="mt-8 rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
                        {error}
                    </div>
                )}
                {order && (
                    <section className="mt-8 space-y-6 rounded-md border border-amber-100 bg-white p-6 shadow-sm">
                        <div className="flex flex-wrap items-center justify-between gap-2">
                            <p className="text-sm text-stone-600">Order {order.id}</p>
                            <span className="rounded-full bg-amber-100 px-2 py-0.5 text-[0.625rem] font-semibold uppercase tracking-wide text-amber-800">
                                {order.status}
                            </span>
                        </div>
                        <p className="text-sm text-stone-600">
                            {order.guest ? "Guest" : "Account"} · {order.customerFirstName} {order.customerLastName}
                        </p>
                        <p className="text-sm text-stone-600">{order.customerEmail}</p>
                        <p className="text-sm text-stone-600">{order.customerPhone}</p>
                        <p className="text-sm capitalize text-stone-600">
                            Payment: {order.paymentStatus} ({order.paymentMethod})
                        </p>

                        <ul className="divide-y divide-amber-100 text-sm">
                            {order.items.map((item) => (
                                <li key={`${item.productId}-${item.productName}`} className="flex justify-between py-2">
                                    <span>
                                        {item.productName} × {item.quantity}
                                    </span>
                                    <span>{money(item.lineTotal)}</span>
                                </li>
                            ))}
                        </ul>
                        <p className="flex justify-between text-base font-semibold">
                            <span>Total</span>
                            <span>{money(order.total)}</span>
                        </p>

                        {address && (
                            <div className="text-sm text-stone-600">
                                <p className="font-semibold text-stone-800">Ship to</p>
                                <p>{address.street}</p>
                                <p>
                                    {address.postalCode} {address.city}
                                </p>
                                <p>{address.country}</p>
                            </div>
                        )}

                        {(order.statusUpdates ?? []).length > 0 && (
                            <div>
                                <h2 className="text-sm font-semibold text-stone-800">Status timeline</h2>
                                <ol className="mt-2 space-y-2 text-sm text-stone-600">
                                    {order.statusUpdates.map((entry) => (
                                        <li key={`${entry.status}-${entry.occurredAt}`}>
                                            <span className="font-semibold capitalize text-stone-800">{entry.status}</span>
                                            {" · "}
                                            {new Date(entry.occurredAt).toLocaleString()}
                                        </li>
                                    ))}
                                </ol>
                            </div>
                        )}

                        {actionError && (
                            <div className="rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
                                {actionError}
                            </div>
                        )}

                        {order.status === "paid" && (
                            <div className="space-y-3">
                                <label className="block text-sm text-stone-700">
                                    <span className="font-semibold">Tracking number</span>
                                    <input
                                        value={tracking}
                                        onChange={(event) => setTracking(event.target.value)}
                                        className="mt-1 w-full rounded-md border border-amber-200 px-3 py-2 text-sm"
                                    />
                                </label>
                                <label className="block text-sm text-stone-700">
                                    <span className="font-semibold">Delivery time frame</span>
                                    <select
                                        value={deliveryWindow}
                                        onChange={(event) => {
                                            const next = event.target.value;
                                            setDeliveryWindow(isDeliveryWindow(next) ? next : "");
                                        }}
                                        className="mt-1 w-full rounded-md border border-amber-200 bg-white px-3 py-2 text-sm text-stone-800"
                                    >
                                        <option value="">Select a time frame</option>
                                        {DELIVERY_WINDOWS.map((window) => (
                                            <option key={window} value={window}>
                                                {window}
                                            </option>
                                        ))}
                                    </select>
                                </label>
                                <button
                                    type="button"
                                    disabled={busy || deliveryWindow === ""}
                                    onClick={() =>
                                        void runAction(() =>
                                            adminOrderApi.patchOrder(accessToken, order.id, {
                                                status: "shipped",
                                                trackingNumber: tracking.trim() || undefined,
                                                deliveryWindow,
                                            }),
                                        )
                                    }
                                    className="rounded-md bg-stone-900 px-5 py-2.5 text-sm font-semibold text-white disabled:cursor-not-allowed disabled:bg-stone-400 disabled:text-stone-100"
                                >
                                    {busy ? "Updating…" : "Mark shipped"}
                                </button>
                                <button
                                    type="button"
                                    disabled={busy}
                                    onClick={() => {
                                        const confirmed = window.confirm(
                                            "Refund this paid order? Stock will be restored.",
                                        );
                                        if (!confirmed) {
                                            return;
                                        }
                                        void runAction(() => adminOrderApi.refundOrder(accessToken, order.id));
                                    }}
                                    className="ml-3 rounded-md border border-red-200 bg-white px-5 py-2.5 text-sm font-semibold text-red-800"
                                >
                                    Refund
                                </button>
                            </div>
                        )}

                        {order.status === "shipped" && (
                            <div className="space-y-3">
                                {order.deliveryWindow && (
                                    <p className="text-sm text-stone-600">
                                        Delivery time frame:{" "}
                                        <span className="font-semibold text-stone-800">{order.deliveryWindow}</span>
                                    </p>
                                )}
                                <button
                                    type="button"
                                    disabled={busy}
                                    onClick={() =>
                                        void runAction(() =>
                                            adminOrderApi.patchOrder(accessToken, order.id, { status: "delivered" }),
                                        )
                                    }
                                    className="rounded-md bg-stone-900 px-5 py-2.5 text-sm font-semibold text-white"
                                >
                                    {busy ? "Updating…" : "Mark delivered"}
                                </button>
                            </div>
                        )}

                        {order.status === "pending" && (
                            <button
                                type="button"
                                disabled={busy}
                                onClick={() => {
                                    const confirmed = window.confirm("Cancel this unprocessed order?");
                                    if (!confirmed) {
                                        return;
                                    }
                                    void runAction(() =>
                                        adminOrderApi.patchOrder(accessToken, order.id, { status: "cancelled" }),
                                    );
                                }}
                                className="rounded-md border border-red-200 bg-white px-5 py-2.5 text-sm font-semibold text-red-800"
                            >
                                Cancel pending order
                            </button>
                        )}
                    </section>
                )}
            </main>
            <Footer />
        </div>
    );
}

export default AdminOrderDetailPage;
