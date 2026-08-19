/**
 * Order confirmation shown from POST /api/checkout 201 router state.
 *
 * Refresh cannot reload the order yet (GET /api/orders/{id} is SC-10.0).
 */
import { Link, useLocation } from "react-router";
import NavBar from "../../components/NavBar.tsx";
import Footer from "../../components/Footer.tsx";
import type { Order } from "../../checkout/types.ts";

function money(amount: number, currency = "EUR"): string {
    return new Intl.NumberFormat("en-US", { style: "currency", currency }).format(amount);
}

function CheckoutConfirmationPage() {
    const location = useLocation();
    const order = (location.state as { order?: Order } | null)?.order;

    return (
        <div className="min-h-screen bg-[#fffaf0] text-stone-900">
            <NavBar />
            <main className="mx-auto max-w-3xl px-4 py-10 sm:px-6 lg:px-8">
                <h1 className="text-3xl font-semibold text-stone-950 sm:text-4xl">Order confirmed</h1>
                {!order && (
                    <div className="mt-8 rounded-md border border-amber-100 bg-white px-6 py-8 shadow-sm">
                        <p className="text-sm text-stone-700">
                            This confirmation is only available right after checkout. Refresh is not supported yet.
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
                        <p className="text-sm text-stone-600">Order {order.id}</p>
                        <p className="mt-1 text-sm capitalize text-stone-600">
                            Status: {order.status} · Payment: {order.paymentStatus}
                        </p>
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
                    </section>
                )}
            </main>
            <Footer />
        </div>
    );
}

export default CheckoutConfirmationPage;
