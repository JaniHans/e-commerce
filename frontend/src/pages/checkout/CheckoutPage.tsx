/**
 * Single-page checkout: contact, shipping, Stripe Payment Element, and order summary.
 *
 * Card PAN/expiry/CVC never leave Stripe's iframe (PCI DSS SAQ A). Empty carts
 * redirect to /cart. Successful payment navigates to the confirmation page.
 */
import { useEffect, useMemo, useState, type FormEvent, type ReactNode } from "react";
import { Link, useNavigate } from "react-router";
import { Elements, PaymentElement, useElements, useStripe } from "@stripe/react-stripe-js";
import { loadStripe, type StripePaymentElementChangeEvent } from "@stripe/stripe-js";
import NavBar from "../../components/NavBar.tsx";
import Footer from "../../components/Footer.tsx";
import { useAuth } from "../../context/useAuth.ts";
import { cartApi } from "../../cart/api.ts";
import { notifyCartUpdated } from "../../cart/cartEvents.ts";
import { isCartError } from "../../cart/types.ts";
import { checkoutApi } from "../../checkout/api.ts";
import { paymentErrorMessage } from "../../checkout/paymentErrors.ts";
import { isCheckoutError, type CheckoutSession, type ShippingMethod } from "../../checkout/types.ts";
import {
    validateCheckoutForm,
    type CheckoutFormValues,
} from "../../checkout/validateCheckoutForm.ts";

const stripePublishableKey = import.meta.env.VITE_STRIPE_PUBLISHABLE_KEY as string | undefined;
const stripePromise = stripePublishableKey ? loadStripe(stripePublishableKey) : null;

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

function money(amount: number, currency: string): string {
    return new Intl.NumberFormat("en-US", {
        style: "currency",
        currency: currency.toUpperCase(),
    }).format(amount);
}

const RETRYABLE_PAYMENT_CODES = new Set([
    "INSUFFICIENT_FUNDS",
    "EXPIRED_CARD",
    "INVALID_CARD",
    "PAYMENT_INCOMPLETE",
    "GATEWAY_TIMEOUT",
]);

function mapCheckoutFieldErrors(errors: Record<string, string>): Record<string, string> {
    const mapped: Record<string, string> = { ...errors };
    const aliases: Array<[string, string]> = [
        ["shippingAddress.street", "street"],
        ["shippingAddress.city", "city"],
        ["shippingAddress.state", "state"],
        ["shippingAddress.postalCode", "postalCode"],
        ["shippingAddress.country", "country"],
    ];
    for (const [from, to] of aliases) {
        if (mapped[from] && !mapped[to]) {
            mapped[to] = mapped[from];
        }
    }
    return mapped;
}

function FieldError({ message }: { message?: string }): ReactNode {
    if (!message) {
        return null;
    }
    return <p className="mt-1 text-xs text-red-700">{message}</p>;
}

function CheckoutPage() {
    const { authenticatedSession } = useAuth();
    const accessToken = authenticatedSession?.accessToken;
    const navigate = useNavigate();

    const [session, setSession] = useState<CheckoutSession | null>(null);
    const [form, setForm] = useState<CheckoutFormValues>(EMPTY_FORM);
    const [loading, setLoading] = useState(true);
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
                paymentMethod: "card",
            }));
            setLoading(false);
        }

        void load();
        return () => {
            cancelled = true;
        };
    }, [accessToken, navigate]);

    const selectedShipping: ShippingMethod | undefined = session?.shippingMethods.find(
        (method) => method.code === form.shippingMethod,
    );
    const shippingAmount = selectedShipping?.amount ?? 0;
    const merchandise = session?.cart.subtotal ?? 0;
    const payable = merchandise + shippingAmount;
    const amountCents = Math.max(1, Math.round(payable * 100));
    const currency = session?.paymentCurrency ?? "";

    const elementsOptions = useMemo(
        () => ({
            mode: "payment" as const,
            amount: amountCents,
            currency,
            appearance: { theme: "stripe" as const },
        }),
        [amountCents, currency],
    );

    return (
        <div className="min-h-screen bg-[#fffaf0] text-stone-900">
            <NavBar />
            <main className="mx-auto max-w-7xl px-4 py-10 sm:px-6 lg:px-8">
                <h1 className="text-3xl font-semibold text-stone-950 sm:text-4xl">Checkout</h1>
                <p className="mt-2 text-sm text-stone-600">
                    Enter contact and shipping details. Card number, expiry, and CVC are collected by Stripe,
                    not by this shop (PCI DSS).
                </p>
                <Link to="/cart" className="mt-3 inline-block text-sm font-semibold text-amber-800 hover:underline">
                    ← Back to cart
                </Link>
                {!accessToken && (
                    <p className="mt-2 text-sm text-stone-600">
                        Already have an account?{" "}
                        <Link to="/login" className="font-semibold text-amber-800 hover:underline">
                            Sign in
                        </Link>{" "}
                        to prefill your details.
                    </p>
                )}

                {loading && <p className="mt-10 text-sm text-stone-600">Loading checkout…</p>}
                {error && (
                    <div className="mt-6 rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
                        {error}
                    </div>
                )}
                {!stripePromise && !loading && (
                    <div className="mt-6 rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
                        Payment is not configured. Set VITE_STRIPE_PUBLISHABLE_KEY in the frontend environment.
                    </div>
                )}

                {!loading && session && stripePromise && currency && (
                    <Elements
                        key={`${amountCents}-${currency}`}
                        stripe={stripePromise}
                        options={elementsOptions}
                    >
                        <CheckoutForm
                            session={session}
                            form={form}
                            setForm={setForm}
                            payable={payable}
                            shippingAmount={shippingAmount}
                            accessToken={accessToken}
                            onBannerError={setError}
                            onSessionChange={setSession}
                        />
                    </Elements>
                )}
            </main>
            <Footer />
        </div>
    );
}

type CheckoutFormProps = {
    session: CheckoutSession;
    form: CheckoutFormValues;
    setForm: (updater: (current: CheckoutFormValues) => CheckoutFormValues) => void;
    payable: number;
    shippingAmount: number;
    accessToken?: string;
    onBannerError: (message: string | null) => void;
    onSessionChange: (session: CheckoutSession) => void;
};

function CheckoutForm({
    session,
    form,
    setForm,
    payable,
    shippingAmount,
    accessToken,
    onBannerError,
    onSessionChange,
}: CheckoutFormProps) {
    const stripe = useStripe();
    const elements = useElements();
    const navigate = useNavigate();
    const [submitting, setSubmitting] = useState(false);
    const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
    const [cardComplete, setCardComplete] = useState(false);
    const [pendingPayment, setPendingPayment] = useState<{ orderId: string; clientSecret: string } | null>(null);

    function update<K extends keyof CheckoutFormValues>(key: K, value: CheckoutFormValues[K]): void {
        setForm((current) => ({ ...current, [key]: value }));
    }

    function onCardChange(event: StripePaymentElementChangeEvent): void {
        setCardComplete(event.complete);
        if (event.complete) {
            setFieldErrors((current) => {
                const next = { ...current };
                delete next.payment;
                return next;
            });
        }
    }

    async function reloadSession(): Promise<void> {
        const result = await checkoutApi.getSession(accessToken);
        if (isCheckoutError(result)) {
            onBannerError(result.message);
            return;
        }
        if (result.cart.items.length === 0) {
            navigate("/cart", { replace: true });
            return;
        }
        onSessionChange(result);
        notifyCartUpdated();
    }

    async function handleSummaryQuantity(itemId: string, quantity: number): Promise<void> {
        if (pendingPayment || quantity < 1) {
            return;
        }
        const result = await cartApi.updateItemQuantity(itemId, { quantity }, accessToken);
        if (isCartError(result)) {
            onBannerError(result.message);
            return;
        }
        await reloadSession();
    }

    async function handleSummaryRemove(itemId: string): Promise<void> {
        if (pendingPayment) {
            return;
        }
        const result = await cartApi.removeItem(itemId, accessToken);
        if (isCartError(result)) {
            onBannerError(result.message);
            return;
        }
        await reloadSession();
    }

    async function handleSubmit(event: FormEvent): Promise<void> {
        event.preventDefault();
        const validationErrors = validateCheckoutForm(form);
        if (!cardComplete) {
            validationErrors.payment = "Enter a valid card number, expiry date, and CVC";
        }
        if (Object.keys(validationErrors).length > 0) {
            setFieldErrors(validationErrors);
            onBannerError("Please correct the highlighted fields before paying");
            return;
        }
        if (!stripe || !elements) {
            onBannerError("Payment form is still loading — please try again");
            return;
        }
        setSubmitting(true);
        setFieldErrors({});
        onBannerError(null);

        try {
            const submitResult = await elements.submit();
            if (submitResult.error) {
                const message = paymentErrorMessage(
                    submitResult.error.decline_code,
                    undefined,
                    submitResult.error.message ?? "Enter a valid card number, expiry date, and CVC",
                );
                setFieldErrors({
                    payment: message,
                });
                onBannerError(message);
                return;
            }

            let orderId = pendingPayment?.orderId;
            let clientSecret = pendingPayment?.clientSecret;
            if (!orderId || !clientSecret) {
                const placed = await checkoutApi.placeOrder(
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
                        paymentMethod: "card",
                    },
                    accessToken,
                );
                if (isCheckoutError(placed)) {
                    if (placed.errors) {
                        setFieldErrors(mapCheckoutFieldErrors(placed.errors));
                    }
                    onBannerError(paymentErrorMessage(undefined, placed.problemCode, placed.message));
                    return;
                }
                clientSecret = placed.paymentClientSecret ?? undefined;
                if (!clientSecret) {
                    onBannerError("Payment could not be started. Please try again.");
                    return;
                }
                orderId = placed.id;
                setPendingPayment({ orderId, clientSecret });
            }

            const confirmed = await stripe.confirmPayment({
                elements,
                clientSecret,
                confirmParams: {
                    return_url: `${window.location.origin}/checkout/confirmation?orderId=${encodeURIComponent(orderId)}`,
                },
                redirect: "if_required",
            });
            if (confirmed.error) {
                const message = paymentErrorMessage(
                    confirmed.error.decline_code,
                    undefined,
                    confirmed.error.message ?? "Payment could not be completed",
                );
                setFieldErrors({
                    payment: message,
                });
                onBannerError(message);
                return;
            }
            const paid = await checkoutApi.confirmPayment(orderId, accessToken);
            if (!isCheckoutError(paid)) {
                setPendingPayment(null);
                notifyCartUpdated();
                navigate("/checkout/confirmation", { state: { order: paid } });
                return;
            }
            const message = paymentErrorMessage(
                undefined,
                paid.problemCode,
                paid.message ?? "Payment could not be completed",
            );
            setFieldErrors({
                payment: message,
            });
            onBannerError(message);
            const retryable = paid.problemCode != null && RETRYABLE_PAYMENT_CODES.has(paid.problemCode);
            if (!retryable) {
                setPendingPayment(null);
                for (const item of session.cart.items) {
                    if (!item.productId) {
                        continue;
                    }
                    const restored = await cartApi.addItem(
                        { productId: item.productId, quantity: item.quantity },
                        accessToken,
                    );
                    if (isCartError(restored)) {
                        break;
                    }
                }
                notifyCartUpdated();
            }
        } finally {
            setSubmitting(false);
        }
    }

    const currency = session.paymentCurrency;

    return (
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
                            <FieldError message={fieldErrors.email} />
                        </label>
                        <label className="text-sm">
                            First name
                            <input
                                value={form.firstName}
                                onChange={(event) => update("firstName", event.target.value)}
                                className="mt-1 w-full rounded-md border border-amber-200 px-3 py-2"
                                autoComplete="given-name"
                            />
                            <FieldError message={fieldErrors.firstName} />
                        </label>
                        <label className="text-sm">
                            Last name
                            <input
                                value={form.lastName}
                                onChange={(event) => update("lastName", event.target.value)}
                                className="mt-1 w-full rounded-md border border-amber-200 px-3 py-2"
                                autoComplete="family-name"
                            />
                            <FieldError message={fieldErrors.lastName} />
                        </label>
                        <label className="text-sm sm:col-span-2">
                            Phone
                            <input
                                value={form.phone}
                                onChange={(event) => update("phone", event.target.value)}
                                className="mt-1 w-full rounded-md border border-amber-200 px-3 py-2"
                                autoComplete="tel"
                            />
                            <FieldError message={fieldErrors.phone} />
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
                            <FieldError message={fieldErrors.street} />
                        </label>
                        <label className="text-sm">
                            City
                            <input
                                value={form.city}
                                onChange={(event) => update("city", event.target.value)}
                                className="mt-1 w-full rounded-md border border-amber-200 px-3 py-2"
                                autoComplete="address-level2"
                            />
                            <FieldError message={fieldErrors.city} />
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
                            <FieldError message={fieldErrors.postalCode} />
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
                            <FieldError message={fieldErrors.country} />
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
                                    {method.label} — {money(method.amount, currency)}
                                </span>
                            </label>
                        ))}
                    </div>
                    <FieldError message={fieldErrors.shippingMethod} />
                </section>

                <section className="rounded-md border border-amber-100 bg-white p-5 shadow-sm">
                    <h2 className="text-lg font-semibold text-stone-950">Payment</h2>
                    <p className="mt-2 text-sm text-stone-600">
                        Card details stay in Stripe&apos;s secure form. This shop never stores PAN or CVC.
                    </p>
                    <div className="mt-4">
                        <PaymentElement onChange={onCardChange} />
                    </div>
                    <FieldError message={fieldErrors.payment} />
                </section>
            </div>

            <aside className="h-fit rounded-md border border-amber-100 bg-white p-5 shadow-sm">
                <h2 className="text-lg font-semibold text-stone-950">Order summary</h2>
                <ul className="mt-4 divide-y divide-amber-100 text-sm">
                    {session.cart.items.map((item) => (
                        <li key={item.id} className="flex flex-col gap-2 py-2">
                            <div className="flex justify-between gap-3">
                                <span>{item.productName}</span>
                                <span>{money(item.lineTotal, currency)}</span>
                            </div>
                            <div className="flex items-center justify-between gap-2">
                                <label className="flex items-center gap-2 text-xs text-stone-600">
                                    Qty
                                    <input
                                        type="number"
                                        min={1}
                                        value={item.quantity}
                                        disabled={Boolean(pendingPayment) || submitting}
                                        onChange={(event) => {
                                            const next = Number(event.target.value);
                                            if (Number.isFinite(next)) {
                                                void handleSummaryQuantity(item.id, next);
                                            }
                                        }}
                                        className="w-16 rounded-md border border-amber-200 px-2 py-1 text-sm"
                                    />
                                </label>
                                <button
                                    type="button"
                                    disabled={Boolean(pendingPayment) || submitting}
                                    onClick={() => void handleSummaryRemove(item.id)}
                                    className="text-xs font-semibold text-red-800 hover:underline disabled:opacity-50"
                                >
                                    Remove
                                </button>
                            </div>
                        </li>
                    ))}
                </ul>
                {pendingPayment && (
                    <p className="mt-2 text-xs text-stone-500">
                        Quantities are locked while payment is in progress.
                    </p>
                )}
                <p className="mt-4 flex justify-between text-sm">
                    <span>Subtotal</span>
                    <span>{money(session.cart.subtotal, currency)}</span>
                </p>
                <p className="mt-1 flex justify-between text-sm">
                    <span>Shipping</span>
                    <span>{money(shippingAmount, currency)}</span>
                </p>
                <p className="mt-3 flex justify-between text-base font-semibold">
                    <span>Total</span>
                    <span>{money(payable, currency)}</span>
                </p>
                <button
                    type="submit"
                    disabled={submitting || !stripe || !elements}
                    className="mt-6 w-full rounded-md bg-stone-900 px-5 py-3 text-sm font-semibold text-white hover:bg-stone-700 disabled:opacity-50"
                >
                    {submitting ? "Processing payment…" : "Pay now"}
                </button>
            </aside>
        </form>
    );
}

export default CheckoutPage;
