/**
 * NavBar cart disclosure: current lines, thumbnails, subtotal, and cart/checkout links.
 *
 * Opens on click (not hover) so keyboard and touch can reach it. Escape and an
 * outside pointer dismiss it. Cart mutations refresh through CART_UPDATED_EVENT.
 */
import { useEffect, useId, useRef, useState } from "react";
import { Link } from "react-router";
import { cartApi } from "../cart/api.ts";
import { CART_UPDATED_EVENT } from "../cart/cartEvents.ts";
import { isCartError, type Cart } from "../cart/types.ts";
import { useAuth } from "../context/useAuth.ts";
import ProductImage from "../pages/product/components/ProductImage.tsx";

const money = new Intl.NumberFormat("en-US", { style: "currency", currency: "EUR" });

/**
 * Renders the cart badge button and the preview panel.
 */
function QuickCartPreview() {
    const { authenticatedSession } = useAuth();
    const panelId = useId();
    const rootRef = useRef<HTMLDivElement>(null);
    const [open, setOpen] = useState(false);
    const [cart, setCart] = useState<Cart | null>(null);

    useEffect(() => {
        let cancelled = false;

        async function loadCart(): Promise<void> {
            const result = await cartApi.getCart(authenticatedSession?.accessToken);
            if (cancelled || isCartError(result)) {
                return;
            }
            setCart(result);
        }

        void loadCart();
        function onCartUpdated(): void {
            void loadCart();
        }
        window.addEventListener(CART_UPDATED_EVENT, onCartUpdated);
        return () => {
            cancelled = true;
            window.removeEventListener(CART_UPDATED_EVENT, onCartUpdated);
        };
    }, [authenticatedSession?.accessToken]);

    useEffect(() => {
        if (!open) {
            return;
        }
        function onPointerDown(event: PointerEvent): void {
            if (rootRef.current && !rootRef.current.contains(event.target as Node)) {
                setOpen(false);
            }
        }
        function onKeyDown(event: KeyboardEvent): void {
            if (event.key === "Escape") {
                event.preventDefault();
                setOpen(false);
            }
        }
        document.addEventListener("pointerdown", onPointerDown);
        document.addEventListener("keydown", onKeyDown);
        return () => {
            document.removeEventListener("pointerdown", onPointerDown);
            document.removeEventListener("keydown", onKeyDown);
        };
    }, [open]);

    const lineCount = cart?.items.length ?? 0;
    const subtotalLabel = cart ? money.format(cart.subtotal) : money.format(0);

    return (
        <div ref={rootRef} className="relative">
            <button
                type="button"
                className="relative flex h-11 w-11 shrink-0 items-center justify-center rounded-full border border-amber-200 bg-white text-stone-800 shadow-sm transition hover:bg-amber-100 focus:outline-none focus-visible:ring-2 focus-visible:ring-amber-500"
                aria-label={lineCount > 0 ? `Cart preview, ${String(lineCount)} items` : "Cart preview"}
                aria-expanded={open}
                aria-controls={panelId}
                aria-haspopup="dialog"
                onClick={() => setOpen((current) => !current)}
            >
                <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                    <path d="M6.5 6h14l-1.4 8.4a2 2 0 0 1-2 1.6H9a2 2 0 0 1-2-1.7L5.3 3H3" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"/>
                    <path d="M9 21a1 1 0 1 0 0-2 1 1 0 0 0 0 2Zm8 0a1 1 0 1 0 0-2 1 1 0 0 0 0 2Z" fill="currentColor"/>
                </svg>
                {lineCount > 0 && (
                    <span className="absolute -right-1 -top-1 flex h-5 min-w-5 items-center justify-center rounded-full bg-stone-900 px-1 text-[0.6875rem] font-semibold text-white">
                        {lineCount}
                    </span>
                )}
            </button>
            {open && (
                <div
                    id={panelId}
                    role="dialog"
                    aria-label="Cart preview"
                    className="absolute right-0 z-50 mt-3 w-80 max-w-[calc(100vw-1.5rem)] rounded-md border border-amber-100 bg-white p-3 shadow-lg"
                >
                    {cart == null || cart.items.length === 0 ? (
                        <p className="px-1 py-3 text-sm text-stone-600">Your cart is empty.</p>
                    ) : (
                        <>
                            <ul className="max-h-64 space-y-3 overflow-auto">
                                {cart.items.map((item) => (
                                    <li key={item.id} className="flex gap-3">
                                        <div className="h-14 w-14 shrink-0 overflow-hidden rounded-md border border-amber-100 bg-amber-50">
                                            <ProductImage
                                                imageUrl={item.imageUrl}
                                                imageVariants={item.imageVariants}
                                                name={item.productName}
                                                sizes="thumb"
                                            />
                                        </div>
                                        <div className="min-w-0 flex-1">
                                            <p className="truncate text-sm font-semibold text-stone-950">
                                                {item.productName}
                                            </p>
                                            <p className="text-xs text-stone-600">
                                                {item.quantity} × {money.format(item.unitPrice)}
                                            </p>
                                        </div>
                                    </li>
                                ))}
                            </ul>
                            <p className="mt-3 border-t border-amber-100 pt-3 text-sm font-semibold text-stone-950">
                                Subtotal {subtotalLabel}
                            </p>
                        </>
                    )}
                    <div className="mt-3 flex flex-wrap gap-2">
                        <Link
                            to="/cart"
                            className="inline-flex flex-1 items-center justify-center rounded-md border border-amber-200 bg-white px-3 py-2 text-sm font-semibold text-stone-800 transition hover:bg-amber-50"
                            onClick={() => setOpen(false)}
                        >
                            View cart
                        </Link>
                        <Link
                            to="/checkout"
                            className="inline-flex flex-1 items-center justify-center rounded-md bg-stone-900 px-3 py-2 text-sm font-semibold text-white transition hover:bg-stone-700"
                            onClick={() => setOpen(false)}
                        >
                            Checkout
                        </Link>
                    </div>
                </div>
            )}
        </div>
    );
}

export default QuickCartPreview;
