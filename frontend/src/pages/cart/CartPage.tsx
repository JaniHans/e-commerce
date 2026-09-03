/**
 * Shopping cart page: line items, quantity updates, remove, and live subtotal.
 */
import { useEffect, useRef, useState } from "react";
import { Link } from "react-router";
import NavBar from "../../components/NavBar.tsx";
import Footer from "../../components/Footer.tsx";
import { useAuth } from "../../context/useAuth.ts";
import { cartApi } from "../../cart/api.ts";
import { notifyCartUpdated } from "../../cart/cartEvents.ts";
import { isCartError, type Cart, type CartItem } from "../../cart/types.ts";
import ProductImage from "../product/components/ProductImage.tsx";
import PageMeta from "../../seo/PageMeta.tsx";
import { ROUTE_META } from "../../seo/routeMeta.ts";

const QUANTITY_DEBOUNCE_MS = 400;

/**
 * Renders the caller's cart from GET /api/cart and supports update/remove.
 */
function CartPage() {
    const { authenticatedSession } = useAuth();
    const accessToken = authenticatedSession?.accessToken;

    const [cart, setCart] = useState<Cart | null>(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);
    const [busyItemId, setBusyItemId] = useState<string | null>(null);
    const [draftQuantities, setDraftQuantities] = useState<Record<string, number>>({});
    const debounceTimers = useRef<Record<string, number>>({});

    useEffect(() => {
        let cancelled = false;

        async function load(): Promise<void> {
            setLoading(true);
            setError(null);
            const result = await cartApi.getCart(accessToken);
            if (cancelled) {
                return;
            }
            if (isCartError(result)) {
                setError(result.message);
                setCart(null);
            } else {
                setCart(result);
            }
            setLoading(false);
        }

        void load();
        return () => {
            cancelled = true;
        };
    }, [accessToken]);

    useEffect(() => {
        const timers = debounceTimers.current;
        return () => {
            Object.values(timers).forEach((timerId) => window.clearTimeout(timerId));
        };
    }, []);

    async function persistQuantity(item: CartItem, quantity: number): Promise<void> {
        if (quantity < 1) {
            return;
        }
        setBusyItemId(item.id);
        setError(null);
        const result = await cartApi.updateItemQuantity(item.id, { quantity }, accessToken);
        if (isCartError(result)) {
            setError(result.message);
        } else {
            setCart(result);
            setDraftQuantities((current) => {
                const next = { ...current };
                delete next[item.id];
                return next;
            });
            notifyCartUpdated();
        }
        setBusyItemId(null);
    }

    function handleQuantityInput(item: CartItem, quantity: number): void {
        if (!Number.isFinite(quantity)) {
            return;
        }
        setDraftQuantities((current) => ({ ...current, [item.id]: quantity }));
        const existing = debounceTimers.current[item.id];
        if (existing) {
            window.clearTimeout(existing);
        }
        debounceTimers.current[item.id] = window.setTimeout(() => {
            void persistQuantity(item, quantity);
        }, QUANTITY_DEBOUNCE_MS);
    }

    async function handleRemove(item: CartItem): Promise<void> {
        setBusyItemId(item.id);
        setError(null);
        const result = await cartApi.removeItem(item.id, accessToken);
        if (isCartError(result)) {
            setError(result.message);
        } else {
            const refreshed = await cartApi.getCart(accessToken);
            if (isCartError(refreshed)) {
                setError(refreshed.message);
            } else {
                setCart(refreshed);
                notifyCartUpdated();
            }
        }
        setBusyItemId(null);
    }

    const subtotalLabel = cart
        ? new Intl.NumberFormat("en-US", { style: "currency", currency: "EUR" }).format(cart.subtotal)
        : "";

    return (
        <div className="min-h-screen bg-stone-50 text-stone-900">
            <PageMeta title={ROUTE_META.cart.title} description={ROUTE_META.cart.description} />
            <NavBar />
            <main className="mx-auto max-w-7xl px-4 py-10 sm:px-6 lg:px-8">
                <h1 className="text-3xl font-semibold text-stone-950 sm:text-4xl">Your cart</h1>
                <p className="mt-2 text-sm text-stone-600">
                    Review items, update quantities, and check your subtotal.
                </p>

                {loading && <p className="mt-10 text-sm text-stone-600">Loading cart…</p>}

                {error && (
                    <div className="mt-8 rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
                        {error}
                    </div>
                )}

                {cart && cart.warnings.length > 0 && (
                    <div className="mt-6 space-y-2">
                        {cart.warnings.map((warning) => (
                            <div
                                key={warning}
                                className="rounded-md border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900"
                            >
                                {warning}
                            </div>
                        ))}
                    </div>
                )}

                {!loading && cart && cart.items.length === 0 && (
                    <div className="mt-10 rounded-md border border-amber-100 bg-white px-6 py-10 text-center shadow-sm">
                        <p className="text-base text-stone-700">Your cart is empty.</p>
                        <Link
                            to="/product"
                            className="mt-6 inline-block rounded-md bg-stone-900 px-5 py-3 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700"
                        >
                            Browse products
                        </Link>
                    </div>
                )}

                {!loading && cart && cart.items.length > 0 && (
                    <section className="mt-8 space-y-4">
                        <ul className="divide-y divide-amber-100 rounded-md border border-amber-100 bg-white shadow-sm">
                            {cart.items.map((item) => {
                                const unitLabel = new Intl.NumberFormat("en-US", {
                                    style: "currency",
                                    currency: "EUR",
                                }).format(item.unitPrice);
                                const lineLabel = new Intl.NumberFormat("en-US", {
                                    style: "currency",
                                    currency: "EUR",
                                }).format(item.lineTotal);
                                const busy = busyItemId === item.id;
                                const quantity = draftQuantities[item.id] ?? item.quantity;
                                const productHref = item.productId ? `/product/${item.productId}` : null;

                                return (
                                    <li
                                        key={item.id}
                                        className="flex flex-col gap-4 p-4 sm:flex-row sm:items-center sm:gap-6"
                                    >
                                        <div className="h-24 w-24 shrink-0 overflow-hidden rounded-md border border-amber-100 bg-[#fffaf0]">
                                            <ProductImage
                                                imageUrl={item.imageUrl}
                                                imageVariants={item.imageVariants}
                                                name={item.productName}
                                                sizes="thumb"
                                            />
                                        </div>
                                        <div className="min-w-0 flex-1">
                                            {productHref ? (
                                                <Link
                                                    to={productHref}
                                                    className="text-base font-semibold text-stone-950 hover:underline"
                                                >
                                                    {item.productName}
                                                </Link>
                                            ) : (
                                                <p className="text-base font-semibold text-stone-950">
                                                    {item.productName}
                                                </p>
                                            )}
                                            <p className="mt-1 text-sm text-stone-600">
                                                {unitLabel} each
                                            </p>
                                        </div>
                                        <div className="flex flex-wrap items-center gap-3">
                                            <label className="flex items-center gap-2 text-sm text-stone-700">
                                                <span className="font-semibold">Qty</span>
                                                <input
                                                    type="number"
                                                    min={1}
                                                    value={quantity}
                                                    disabled={busy}
                                                    onChange={(event) => {
                                                        const next = Number(event.target.value);
                                                        handleQuantityInput(item, next);
                                                    }}
                                                    className="w-20 rounded-md border border-amber-200 bg-white px-2 py-1.5 text-sm"
                                                />
                                            </label>
                                            <span className="text-sm font-semibold text-stone-900">
                                                {lineLabel}
                                            </span>
                                            <button
                                                type="button"
                                                disabled={busy}
                                                onClick={() => void handleRemove(item)}
                                                className="rounded-md border border-red-200 bg-red-50 px-3 py-1.5 text-sm font-semibold text-red-800 transition hover:bg-red-100 disabled:opacity-50"
                                            >
                                                Remove
                                            </button>
                                        </div>
                                    </li>
                                );
                            })}
                        </ul>

                        <div className="flex flex-col items-stretch justify-between gap-4 rounded-md border border-amber-100 bg-white px-5 py-4 shadow-sm sm:flex-row sm:items-center">
                            <p className="text-lg font-semibold text-stone-950">
                                Subtotal: {subtotalLabel}
                            </p>
                            <div className="flex flex-col gap-3 sm:flex-row">
                                <Link
                                    to="/product"
                                    className="rounded-md border border-amber-200 bg-white px-5 py-3 text-center text-sm font-semibold text-stone-800 transition hover:bg-amber-50"
                                >
                                    Continue browsing
                                </Link>
                                <Link
                                    to="/checkout"
                                    className="rounded-md bg-stone-900 px-5 py-3 text-center text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700"
                                >
                                    Checkout
                                </Link>
                            </div>
                        </div>
                    </section>
                )}

                {!loading && cart && cart.recommendations.length > 0 && (
                    <section className="mt-12">
                        <h2 className="text-xl font-semibold text-stone-950">You might also like</h2>
                        <ul className="mt-4 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
                            {cart.recommendations.map((item) => (
                                <li
                                    key={item.productId}
                                    className="rounded-md border border-amber-100 bg-white p-4 shadow-sm"
                                >
                                    <Link to={`/product/${item.productId}`} className="block">
                                        <div className="h-32 overflow-hidden rounded-md bg-[#fffaf0]">
                                            <ProductImage
                                                imageUrl={item.imageUrl}
                                                imageVariants={item.imageVariants}
                                                name={item.name}
                                                sizes="thumb"
                                            />
                                        </div>
                                        <p className="mt-3 text-sm font-semibold text-stone-950">{item.name}</p>
                                        <p className="mt-1 text-sm text-stone-600">
                                            {new Intl.NumberFormat("en-US", {
                                                style: "currency",
                                                currency: "EUR",
                                            }).format(item.price)}
                                        </p>
                                    </Link>
                                </li>
                            ))}
                        </ul>
                    </section>
                )}
            </main>
            <Footer />
        </div>
    );
}

export default CartPage;
