/**
 * Authenticated order detail: lines, totals, shipping, payment, timeline, pending cancel.
 */
import { useEffect, useState } from "react";
import { Link, useParams } from "react-router";
import NavBar from "../../components/NavBar.tsx";
import Footer from "../../components/Footer.tsx";
import PageMeta from "../../seo/PageMeta.tsx";
import { ROUTE_META } from "../../seo/routeMeta.ts";
import { useAuth } from "../../context/useAuth.ts";
import { orderApi } from "../../order/api.ts";
import { isOrderError, type Order } from "../../order/types.ts";

function money(amount: number): string {
    return new Intl.NumberFormat("en-US", { style: "currency", currency: "EUR" }).format(amount);
}

function cancelErrorMessage(code: number, problemCode: string | undefined, fallback: string): string {
    if (code === 409 || problemCode === "ORDER_NOT_CANCELLABLE") {
        return "This order can no longer be cancelled.";
    }
    if (problemCode === "ORDER_NOT_REFUNDABLE") {
        return "This order cannot be refunded.";
    }
    return fallback;
}

/**
 * Renders one owned order and optional pending cancellation.
 */
function OrderDetailPage() {
    const { orderId } = useParams<{ orderId: string }>();
    const { authenticatedSession } = useAuth();
    const accessToken = authenticatedSession?.accessToken ?? "";

    const [order, setOrder] = useState<Order | null>(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);
    const [cancelError, setCancelError] = useState<string | null>(null);
    const [cancelling, setCancelling] = useState(false);

    useEffect(() => {
        if (!accessToken || !orderId) {
            return;
        }
        let cancelled = false;

        async function load(): Promise<void> {
            setLoading(true);
            setError(null);
            const result = await orderApi.getOrder(accessToken, orderId as string);
            if (cancelled) {
                return;
            }
            if (isOrderError(result)) {
                setError(result.code === 404 ? "Order not found" : result.message);
                setOrder(null);
            } else {
                setOrder(result);
            }
            setLoading(false);
        }

        void load();
        return () => {
            cancelled = true;
        };
    }, [accessToken, orderId]);

    async function handleCancel(): Promise<void> {
        if (!accessToken || !orderId || cancelling) {
            return;
        }
        if (order?.status === "paid") {
            const confirmed = window.confirm(
                "Cancel this paid order? The card payment will be refunded.",
            );
            if (!confirmed) {
                return;
            }
        }
        setCancelling(true);
        setCancelError(null);
        const result = await orderApi.cancelOrder(accessToken, orderId);
        setCancelling(false);
        if (isOrderError(result)) {
            setCancelError(cancelErrorMessage(result.code, result.problemCode, result.message));
            return;
        }
        setOrder(result);
    }

    const address = order?.shippingAddress;

    return (
        <div className="min-h-screen bg-[#fffaf0] text-stone-900">
            <PageMeta title={ROUTE_META.orderDetail.title} description={ROUTE_META.orderDetail.description} />
            <NavBar />
            <main className="mx-auto max-w-3xl px-4 py-10 sm:px-6 lg:px-8">
                <Link
                    to="/account/orders"
                    className="text-sm font-semibold text-amber-800 underline-offset-2 hover:underline"
                >
                    ← Back to orders
                </Link>
                <h1 className="mt-4 text-3xl font-semibold text-stone-950">Order details</h1>

                {loading && <p className="mt-10 text-sm text-stone-600">Loading order…</p>}

                {error && (
                    <div className="mt-8 rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
                        {error}
                    </div>
                )}

                {order && (
                    <section className="mt-8 rounded-md border border-amber-100 bg-white p-6 shadow-sm">
                        <div className="flex flex-wrap items-center justify-between gap-2">
                            <p className="text-sm text-stone-600">Order {order.id}</p>
                            <span className="rounded-full bg-amber-100 px-2 py-0.5 text-[0.625rem] font-semibold uppercase tracking-wide text-amber-800">
                                {order.status}
                            </span>
                        </div>
                        <p className="mt-2 text-sm text-stone-600">
                            Placed {new Date(order.createdAt).toLocaleString()}
                        </p>
                        <p className="mt-1 text-sm capitalize text-stone-600">
                            Payment: {order.paymentStatus} ({order.paymentMethod})
                        </p>
                        {order.trackingNumber ? (
                            <p className="mt-1 text-sm text-stone-600">
                                Tracking: {order.trackingNumber}
                            </p>
                        ) : null}

                        <ul className="mt-6 divide-y divide-amber-100 text-sm">
                            {order.items.map((item) => (
                                <li key={`${item.productId}-${item.productName}`} className="flex justify-between py-2">
                                    <span>
                                        {item.productName} × {item.quantity}
                                    </span>
                                    <span>{money(item.lineTotal)}</span>
                                </li>
                            ))}
                        </ul>
                        <p className="mt-4 flex justify-between text-sm">
                            <span>Subtotal</span>
                            <span>{money(order.subtotal)}</span>
                        </p>
                        <p className="mt-1 flex justify-between text-sm">
                            <span>Shipping</span>
                            <span>{money(order.shippingAmount)}</span>
                        </p>
                        <p className="mt-3 flex justify-between text-base font-semibold">
                            <span>Total</span>
                            <span>{money(order.total)}</span>
                        </p>

                        {address && (
                            <div className="mt-6 text-sm text-stone-600">
                                <p className="font-semibold text-stone-800">Ship to</p>
                                <p>{address.street}</p>
                                <p>
                                    {address.postalCode} {address.city}
                                </p>
                                {address.state ? <p>{address.state}</p> : null}
                                <p>{address.country}</p>
                            </div>
                        )}

                        {(order.statusUpdates ?? []).length > 0 && (
                            <div className="mt-6">
                                <h2 className="text-sm font-semibold text-stone-800">Status timeline</h2>
                                <ol className="mt-2 space-y-2 text-sm text-stone-600">
                                    {(order.statusUpdates ?? []).map((entry) => (
                                        <li key={`${entry.status}-${entry.occurredAt}`}>
                                            <span className="font-semibold capitalize text-stone-800">{entry.status}</span>
                                            {" · "}
                                            {new Date(entry.occurredAt).toLocaleString()}
                                        </li>
                                    ))}
                                </ol>
                            </div>
                        )}

                        {cancelError && (
                            <div className="mt-6 rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
                                {cancelError}
                            </div>
                        )}

                        {order.cancellable && (
                            <button
                                type="button"
                                onClick={() => void handleCancel()}
                                disabled={cancelling}
                                className="mt-6 rounded-md border border-red-200 bg-white px-5 py-2.5 text-sm font-semibold text-red-800 shadow-sm transition hover:bg-red-50 disabled:cursor-not-allowed disabled:text-stone-400"
                            >
                                {cancelling
                                    ? "Cancelling…"
                                    : order.status === "paid"
                                      ? "Cancel and refund"
                                      : "Cancel order"}
                            </button>
                        )}
                    </section>
                )}
            </main>
            <Footer />
        </div>
    );
}

export default OrderDetailPage;
