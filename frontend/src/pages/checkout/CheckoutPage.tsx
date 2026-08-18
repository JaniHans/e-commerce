/**
 * Single-page checkout: contact, shipping, method selection, and order summary.
 *
 * Empty carts redirect to /cart. Prefill comes from GET /api/checkout; empty
 * profile fields stay empty. Successful POST navigates to the confirmation page
 * with the 201 payload. This page does not call /api/profile.
 */
import { useEffect, useState, type FormEvent } from "react";
import { Link, useNavigate } from "react-router";
import NavBar from "../../components/NavBar.tsx";
import Footer from "../../components/Footer.tsx";
import { useAuth } from "../../context/useAuth.ts";
import { checkoutApi } from "../../checkout/api.ts";
import { isCheckoutError, type CheckoutSession, type ShippingMethod } from "../../checkout/types.ts";
import {
    validateCheckoutForm,
    type CheckoutFormValues,
} from "../../checkout/validateCheckoutForm.ts";

const EMPTY_FORM: CheckoutFormValues = {
    email: "",
    firstName: "",
    lastName: "",
    phone: "",
    street: "",
    city: "",
    state: "",
    postalCode: "",
    country: "",
    shippingMethod: "standard",
    paymentMethod: "card",
};

function money(amount: number): string {
    return new Intl.NumberFormat("en-US", { style: "currency", currency: "EUR" }).format(amount);
}

function CheckoutPage() {
    const { authenticatedSession } = useAuth();
    const accessToken = authenticatedSession?.accessToken;
    const navigate = useNavigate();

    const [session, setSession] = useState<CheckoutSession | null>(null);
    const [form, setForm] = useState<CheckoutFormValues>(EMPTY_FORM);
    const [loading, setLoading] = useState(true);
    const [submitting, setSubmitting] = useState(false);
    const [error, setError] = useState<string | null>(null);

    useEffect(() => {
        let cancelled = false;

        async function load(): Promise<void> {
            setLoading(true);
            setError(null);
            const result = await checkoutApi.getSession(accessToken);
            if (cancelled) {
                return;
            }
            if (isCheckoutError(result)) {
                setError(result.message);
                setSession(null);
                setLoading(false);
                return;
            }
            if (result.cart.items.length === 0) {
                navigate("/cart", { replace: true });
                return;
            }
            setSession(result);
            const prefill = result.prefill;
            const address = prefill.shippingAddress;
            setForm((current) => ({
                ...current,
                email: prefill.email ?? "",
                firstName: prefill.firstName ?? "",
                lastName: prefill.lastName ?? "",
                phone: prefill.phone ?? "",
                street: address?.street ?? "",
                city: address?.city ?? "",
                state: address?.state ?? "",
                postalCode: address?.postalCode ?? "",
                country: address?.country || result.allowedCountries[0] || "",
                shippingMethod: result.shippingMethods[0]?.code ?? "standard",
            }));
            setLoading(false);
        }

        void load();
        return () => {
            cancelled = true;
        };
    }, [accessToken, navigate]);

    function update<K extends keyof CheckoutFormValues>(key: K, value: CheckoutFormValues[K]): void {
        setForm((current) => ({ ...current, [key]: value }));
    }

    async function handleSubmit(event: FormEvent): Promise<void> {
        event.preventDefault();
        const validationError = validateCheckoutForm(form);
        if (validationError) {
            setError(validationError);
            return;
        }
        setSubmitting(true);
        setError(null);
        const result = await checkoutApi.placeOrder(
            {
                email: form.email.trim(),
                firstName: form.firstName.trim(),
                lastName: form.lastName.trim(),
                phone: form.phone.trim(),
                shippingAddress: {
                    street: form.street.trim(),
                    city: form.city.trim(),
                    state: form.state.trim() || null,
                    postalCode: form.postalCode.trim(),
                    country: form.country.trim().toUpperCase(),
                },
                shippingMethod: form.shippingMethod,
                paymentMethod: form.paymentMethod as "card" | "paypal" | "manual",
            },
            accessToken,
        );
        setSubmitting(false);
        if (isCheckoutError(result)) {
            setError(result.message);
            return;
        }
        navigate("/checkout/confirmation", { state: { order: result } });
    }

    const selectedShipping: ShippingMethod | undefined = session?.shippingMethods.find(
        (method) => method.code === form.shippingMethod,
    );
    const shippingAmount = selectedShipping?.amount ?? 0;
    const merchandise = session?.cart.subtotal ?? 0;
    const payable = merchandise + shippingAmount;

    return (
        <div className="min-h-screen bg-[#fffaf0] text-stone-900">
            <NavBar />
            <main className="mx-auto max-w-7xl px-4 py-10 sm:px-6 lg:px-8">
                <h1 className="text-3xl font-semibold text-stone-950 sm:text-4xl">Checkout</h1>
                <p className="mt-2 text-sm text-stone-600">
                    Enter contact and shipping details for this order. Card numbers are not collected here.
                </p>
                <Link to="/cart" className="mt-3 inline-block text-sm font-semibold text-amber-800 hover:underline">
                    ← Back to cart
                </Link>

                {loading && <p className="mt-10 text-sm text-stone-600">Loading checkout…</p>}
                {error && (
                    <div className="mt-6 rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
                        {error}
                    </div>
                )}

                {!loading && session && (
                    <form onSubmit={(event) => void handleSubmit(event)} className="mt-8 grid gap-8 lg:grid-cols-[1fr_20rem]">
                        <div className="space-y-8">
                            <section className="rounded-md border border-amber-100 bg-white p-5 shadow-sm">
                                <h2 className="text-lg font-semibold text-stone-950">Contact</h2>
                                <div className="mt-4 grid gap-4 sm:grid-cols-2">
                                    <label className="text-sm sm:col-span-2">
                                        Email
                                        <input
                                            type="email"
                                            value={form.email}
                                            onChange={(event) => update("email", event.target.value)}
                                            className="mt-1 w-full rounded-md border border-amber-200 px-3 py-2"
                                            autoComplete="email"
                                        />
                                    </label>
                                    <label className="text-sm">
                                        First name
                                        <input
                                            value={form.firstName}
                                            onChange={(event) => update("firstName", event.target.value)}
                                            className="mt-1 w-full rounded-md border border-amber-200 px-3 py-2"
                                            autoComplete="given-name"
                                        />
                                    </label>
                                    <label className="text-sm">
                                        Last name
                                        <input
                                            value={form.lastName}
                                            onChange={(event) => update("lastName", event.target.value)}
                                            className="mt-1 w-full rounded-md border border-amber-200 px-3 py-2"
                                            autoComplete="family-name"
                                        />
                                    </label>
                                    <label className="text-sm sm:col-span-2">
                                        Phone
                                        <input
                                            value={form.phone}
                                            onChange={(event) => update("phone", event.target.value)}
                                            className="mt-1 w-full rounded-md border border-amber-200 px-3 py-2"
                                            autoComplete="tel"
                                        />
                                    </label>
                                </div>
                            </section>

                            <section className="rounded-md border border-amber-100 bg-white p-5 shadow-sm">
                                <h2 className="text-lg font-semibold text-stone-950">Shipping address</h2>
                                <div className="mt-4 grid gap-4 sm:grid-cols-2">
                                    <label className="text-sm sm:col-span-2">
                                        Street
                                        <input
                                            value={form.street}
                                            onChange={(event) => update("street", event.target.value)}
                                            className="mt-1 w-full rounded-md border border-amber-200 px-3 py-2"
                                            autoComplete="street-address"
                                        />
                                    </label>
                                    <label className="text-sm">
                                        City
                                        <input
                                            value={form.city}
                                            onChange={(event) => update("city", event.target.value)}
                                            className="mt-1 w-full rounded-md border border-amber-200 px-3 py-2"
                                            autoComplete="address-level2"
                                        />
                                    </label>
                                    <label className="text-sm">
                                        State / region
                                        <input
                                            value={form.state}
                                            onChange={(event) => update("state", event.target.value)}
                                            className="mt-1 w-full rounded-md border border-amber-200 px-3 py-2"
                                            autoComplete="address-level1"
                                        />
                                    </label>
                                    <label className="text-sm">
                                        Postal code
                                        <input
                                            value={form.postalCode}
                                            onChange={(event) => update("postalCode", event.target.value)}
                                            className="mt-1 w-full rounded-md border border-amber-200 px-3 py-2"
                                            autoComplete="postal-code"
                                        />
                                    </label>
                                    <label className="text-sm">
                                        Country
                                        <select
                                            value={form.country}
                                            onChange={(event) => update("country", event.target.value)}
                                            className="mt-1 w-full rounded-md border border-amber-200 px-3 py-2"
                                        >
                                            {session.allowedCountries.map((code) => (
                                                <option key={code} value={code}>
                                                    {code}
                                                </option>
                                            ))}
                                        </select>
                                    </label>
                                </div>
                            </section>

                            <section className="rounded-md border border-amber-100 bg-white p-5 shadow-sm">
                                <h2 className="text-lg font-semibold text-stone-950">Shipping method</h2>
                                <div className="mt-4 space-y-2">
                                    {session.shippingMethods.map((method) => (
                                        <label key={method.code} className="flex items-center gap-3 text-sm">
                                            <input
                                                type="radio"
                                                name="shippingMethod"
                                                value={method.code}
                                                checked={form.shippingMethod === method.code}
                                                onChange={() => update("shippingMethod", method.code)}
                                            />
                                            <span>
                                                {method.label} — {money(method.amount)}
                                            </span>
                                        </label>
                                    ))}
                                </div>
                            </section>

                            <section className="rounded-md border border-amber-100 bg-white p-5 shadow-sm">
                                <h2 className="text-lg font-semibold text-stone-950">Payment method</h2>
                                <div className="mt-4 space-y-2">
                                    {(["card", "paypal", "manual"] as const).map((method) => (
                                        <label key={method} className="flex items-center gap-3 text-sm capitalize">
                                            <input
                                                type="radio"
                                                name="paymentMethod"
                                                value={method}
                                                checked={form.paymentMethod === method}
                                                onChange={() => update("paymentMethod", method)}
                                            />
                                            {method}
                                        </label>
                                    ))}
                                </div>
                                {form.paymentMethod === "card" && (
                                    <p className="mt-4 text-sm text-stone-600">
                                        Card details will be collected by Stripe Elements in a later release (PCI DSS).
                                        This shop does not collect PAN or CVV.
                                    </p>
                                )}
                            </section>
                        </div>

                        <aside className="h-fit rounded-md border border-amber-100 bg-white p-5 shadow-sm">
                            <h2 className="text-lg font-semibold text-stone-950">Order summary</h2>
                            <ul className="mt-4 divide-y divide-amber-100 text-sm">
                                {session.cart.items.map((item) => (
                                    <li key={item.id} className="flex justify-between gap-3 py-2">
                                        <span>
                                            {item.productName} × {item.quantity}
                                        </span>
                                        <span>{money(item.lineTotal)}</span>
                                    </li>
                                ))}
                            </ul>
                            <p className="mt-4 flex justify-between text-sm">
                                <span>Subtotal</span>
                                <span>{money(merchandise)}</span>
                            </p>
                            <p className="mt-1 flex justify-between text-sm">
                                <span>Shipping</span>
                                <span>{money(shippingAmount)}</span>
                            </p>
                            <p className="mt-3 flex justify-between text-base font-semibold">
                                <span>Total</span>
                                <span>{money(payable)}</span>
                            </p>
                            <button
                                type="submit"
                                disabled={submitting}
                                className="mt-6 w-full rounded-md bg-stone-900 px-5 py-3 text-sm font-semibold text-white hover:bg-stone-700 disabled:opacity-50"
                            >
                                {submitting ? "Placing order…" : "Place order"}
                            </button>
                        </aside>
                    </form>
                )}
            </main>
            <Footer />
        </div>
    );
}

export default CheckoutPage;
