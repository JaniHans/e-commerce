/**
 * Order confirmation after pay-now or Stripe 3DS return_url.
 *
 * Query `orderId` rehydrates the page when navigation state is absent.
 * Signed-in shoppers use GET /api/orders/{id}; guests reuse confirmPayment
 * (GET orders is USER-only).
 */
import { useEffect, useState } from "react";
import { Link, useLocation, useSearchParams } from "react-router";
import NavBar from "../../components/NavBar.tsx";
import Footer from "../../components/Footer.tsx";
import PageMeta from "../../seo/PageMeta.tsx";
import { ROUTE_META } from "../../seo/routeMeta.ts";
import { useAuth } from "../../context/useAuth.ts";
import { checkoutApi } from "../../checkout/api.ts";
import { isCheckoutError, type Order } from "../../checkout/types.ts";
import { paymentErrorMessage } from "../../checkout/paymentErrors.ts";
import { orderApi } from "../../order/api.ts";
import { isOrderError } from "../../order/types.ts";

function money(amount: number, currency = "EUR"): string {
    return new Intl.NumberFormat("en-US", { style: "currency", currency }).format(amount);
}

function deliveryWindowLabel(order: Order): string | null {
    const min = order.estimatedDeliveryDaysMin;
    const max = order.estimatedDeliveryDaysMax;
    if (min == null || max == null) {
        return null;
    }
    if (min === max) {
        return `${min} day${min === 1 ? "" : "s"}`;
    }
    return `${min}–${max} days`;
}

function CheckoutConfirmationPage() {
    const location = useLocation();
    const [searchParams] = useSearchParams();
    const { authenticatedSession } = useAuth();
    const accessToken = authenticatedSession?.accessToken;
    const stateOrder = (location.state as { order?: Order } | null)?.order;
    const queryOrderId = searchParams.get("orderId");
    const redirectStatus = searchParams.get("redirect_status");

    const [order, setOrder] = useState<Order | undefined>(stateOrder);
    const [loading, setLoading] = useState(!stateOrder && Boolean(queryOrderId));
    const [error, setError] = useState<string | null>(
        redirectStatus === "failed" ? "Payment was not completed" : null,
    );

    useEffect(() => {
        if (stateOrder || !queryOrderId) {
            return;
        }
        let cancelled = false;

        async function rehydrate(): Promise<void> {
            setLoading(true);
            if (accessToken) {
                const result = await orderApi.getOrder(accessToken, queryOrderId as string);
                if (cancelled) {
                    return;
                }
                if (isOrderError(result)) {
                    setError(paymentErrorMessage(undefined, result.problemCode, result.message));
                    setOrder(undefined);
                    setLoading(false);
                    return;
                }
                setOrder(result);
                setError(null);
                setLoading(false);
                return;
            }

            const result = await checkoutApi.confirmPayment(queryOrderId as string, accessToken);
            if (cancelled) {
                return;
            }
            if (isCheckoutError(result)) {
                setError(paymentErrorMessage(undefined, result.problemCode, result.message));
                setOrder(undefined);
                setLoading(false);
                return;
            }
            setOrder(result);
            setError(null);
            setLoading(false);
        }

        void rehydrate();
        return () => {
            cancelled = true;
        };
    }, [accessToken, queryOrderId, stateOrder]);

    const windowLabel = order ? deliveryWindowLabel(order) : null;

    return (
        <div className="min-h-screen bg-stone-50 text-stone-900">
            <PageMeta title={ROUTE_META.checkoutConfirmation.title} description={ROUTE_META.checkoutConfirmation.description} />
            <NavBar />
            <main className="mx-auto max-w-3xl px-4 py-10 sm:px-6 lg:px-8">
                <h1 className="text-3xl font-semibold text-stone-950 sm:text-4xl">Order confirmed</h1>
                {loading && <p className="mt-10 text-sm text-stone-600">Loading order…</p>}
                {error && !loading && (
                    <div className="mt-8 rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
                        {error}
                        <div>
                            <Link
                                to="/checkout"
                                className="mt-4 inline-block rounded-md bg-stone-900 px-5 py-3 text-sm font-semibold text-white"
                            >
                                Back to checkout
                            </Link>
                        </div>
                    </div>
                )}
                {!loading && !order && !error && (
                    <div className="mt-8 rounded-md border border-amber-100 bg-white px-6 py-8 shadow-sm">
                        <p className="text-sm text-stone-700">
                            Open this page from checkout, or add the order reference to the URL as
                            {" "}
                            <code className="rounded bg-amber-50 px-1">?orderId=</code>
                            .
                        </p>
                        <Link
                            to="/cart"
                            className="mt-6 inline-block rounded-md bg-stone-900 px-5 py-3 text-sm font-semibold text-white"
                        >
                            Back to cart
                        </Link>
                    </div>
                )}
                {order && (
                    <section className="mt-8 rounded-md border border-amber-100 bg-white p-6 shadow-sm">
                        <p className="text-sm font-semibold text-stone-800">
                            Order reference {order.id}
                        </p>
                        <p className="mt-1 text-sm capitalize text-stone-600">
                            Status: {order.status} · Payment: {order.paymentStatus}
                        </p>
                        {windowLabel && (
                            <p className="mt-3 text-sm text-stone-700">
                                Estimated delivery: {windowLabel}
                            </p>
                        )}
                        <p className="mt-3 text-sm text-stone-600">
                            A confirmation email is sent after payment succeeds.
                        </p>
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
                            <span>Shipping ({order.shippingAddress.country})</span>
                            <span>{money(order.shippingAmount)}</span>
                        </p>
                        <p className="mt-3 flex justify-between text-base font-semibold">
                            <span>Total</span>
                            <span>{money(order.total)}</span>
                        </p>
                        <div className="mt-6 text-sm text-stone-600">
                            <p className="font-semibold text-stone-800">Ship to</p>
                            <p>{order.shippingAddress.street}</p>
                            <p>
                                {order.shippingAddress.postalCode} {order.shippingAddress.city}
                            </p>
                            <p>{order.shippingAddress.country}</p>
                        </div>
                        <Link
                            to="/product"
                            className="mt-8 inline-block rounded-md bg-stone-900 px-5 py-3 text-sm font-semibold text-white"
                        >
                            Continue browsing
                        </Link>
                        {accessToken ? (
                            <Link
                                to="/account/orders"
                                className="mt-8 ml-3 inline-block rounded-md border border-amber-200 bg-white px-5 py-3 text-sm font-semibold text-stone-800"
                            >
                                View my orders
                            </Link>
                        ) : null}
                    </section>
                )}
            </main>
            <Footer />
        </div>
    );
}

export default CheckoutConfirmationPage;
