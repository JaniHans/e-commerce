/**
 * Global storefront navigation bar.
 *
 * Adapts to the current session: signed-in users see a personalized greeting,
 * a cart shortcut, and an orders link, plus an account menu exposing account
 * settings and logout. Signed-out visitors and guests only see the cart and an
 * account menu that routes them through the login flow when they pick account
 * settings.
 */
import { Link, useLocation, useNavigate } from "react-router";
import { useEffect, useState } from "react";
import { authApi } from "../auth/api.ts";
import { cartApi } from "../cart/api.ts";
import { CART_UPDATED_EVENT } from "../cart/cartEvents.ts";
import { isCartError } from "../cart/types.ts";
import { useAuth } from "../context/useAuth.ts";

const ADMIN_AUTHORITY = "ADMIN";

/**
 * Renders the top navigation bar and handles session logout.
 *
 * @returns The navigation bar element.
 */
function NavBar() {
    const { authenticatedSession, logout } = useAuth();
    const navigate = useNavigate();
    const location = useLocation();
    const isAuthenticated = authenticatedSession !== null;
    const isAdmin = authenticatedSession?.authority === ADMIN_AUTHORITY;
    const greetingName = authenticatedSession?.displayName?.trim();
    const [cartLineCount, setCartLineCount] = useState(0);

    useEffect(() => {
        let cancelled = false;

        async function loadCount(): Promise<void> {
            const result = await cartApi.getCart(authenticatedSession?.accessToken);
            if (cancelled || isCartError(result)) {
                return;
            }
            setCartLineCount(result.items.length);
        }

        void loadCount();
        function onCartUpdated(): void {
            void loadCount();
        }
        window.addEventListener(CART_UPDATED_EVENT, onCartUpdated);
        return () => {
            cancelled = true;
            window.removeEventListener(CART_UPDATED_EVENT, onCartUpdated);
        };
    }, [authenticatedSession?.accessToken, location.pathname]);

    /**
     * Revokes the server session, clears the in-memory session, and returns home.
     *
     * The local session is cleared regardless of the server outcome so the user
     * is never left in a stale authenticated state in the browser.
     */
    async function handleLogout(): Promise<void> {
        await authApi.logout();
        logout();
        navigate("/");
    }

    return (
        <header className="sticky top-0 z-50 border-b border-amber-100 bg-[#fffaf0]/95 shadow-sm backdrop-blur">
            <nav className="mx-auto flex min-h-[76px] max-w-7xl items-center gap-4 px-4 py-2 sm:px-6 lg:px-8">
                <div className="flex shrink-0 items-center gap-2">
                    <Link to="/" className="flex shrink-0 items-center" aria-label="Profumo home">
                        <svg className="h-14 w-40 sm:h-16 sm:w-48" viewBox="0 0 320 200" fill="none" aria-hidden="true">
                            <g fill="#d2b78f" stroke="#2f2a24" strokeWidth="2.2" strokeLinejoin="round">
                                <polygon points="120,8 142,8 153,27 142,46 120,46 109,27"/>
                                <polygon points="200,8 222,8 233,27 222,46 200,46 189,27"/>
                                <polygon points="80,46 102,46 113,65 102,84 80,84 69,65"/>
                                <polygon points="120,46 142,46 153,65 142,84 120,84 109,65"/>
                                <polygon points="160,46 182,46 193,65 182,84 160,84 149,65"/>
                                <polygon points="200,46 222,46 233,65 222,84 200,84 189,65"/>
                                <polygon points="240,46 262,46 273,65 262,84 240,84 229,65"/>
                                <polygon points="40,84 62,84 73,103 62,122 40,122 29,103"/>
                                <polygon points="80,84 102,84 113,103 102,122 80,122 69,103"/>
                                <polygon points="120,84 142,84 153,103 142,122 120,122 109,103"/>
                                <polygon points="160,84 182,84 193,103 182,122 160,122 149,103"/>
                                <polygon points="200,84 222,84 233,103 222,122 200,122 189,103"/>
                                <polygon points="240,84 262,84 273,103 262,122 240,122 229,103"/>
                                <polygon points="280,84 302,84 313,103 302,122 280,122 269,103"/>
                                <polygon points="80,122 102,122 113,141 102,160 80,160 69,141"/>
                                <polygon points="120,122 142,122 153,141 142,160 120,160 109,141"/>
                                <polygon points="160,122 182,122 193,141 182,160 160,160 149,141"/>
                                <polygon points="200,122 222,122 233,141 222,160 200,160 189,141"/>
                                <polygon points="240,122 262,122 273,141 262,160 240,160 229,141"/>
                                <polygon points="160,160 182,160 193,179 182,198 160,198 149,179"/>
                            </g>
                            <text x="88" y="134" fill="#050505" fontFamily="'Bodoni 72', 'Bodoni MT', Didot, 'Times New Roman', serif" fontSize="118" fontStyle="italic" fontWeight="700" letterSpacing="-8">N</text>
                            <text x="183" y="134" fill="#050505" fontFamily="'Bodoni 72', 'Bodoni MT', Didot, 'Times New Roman', serif" fontSize="118" fontStyle="italic" fontWeight="700" letterSpacing="-8">A</text>
                        </svg>
                    </Link>
                    {isAdmin && (
                        <Link
                            to="/admin"
                            className="rounded-md px-2 py-1.5 text-sm font-semibold text-stone-800 transition hover:bg-amber-100 hover:text-stone-950"
                        >
                            Admin
                        </Link>
                    )}
                    <Link
                        to="/product"
                        className="rounded-md px-2 py-1.5 text-sm font-semibold text-stone-800 transition hover:bg-amber-100 hover:text-stone-950"
                    >
                        Products
                    </Link>
                </div>

                <form
                    className="hidden flex-[1.4] items-center md:flex"
                    role="search"
                    onSubmit={(event) => {
                        event.preventDefault();
                        const form = event.currentTarget;
                        const data = new FormData(form);
                        const q = String(data.get("search") ?? "").trim();
                        const params = new URLSearchParams();
                        if (q) {
                            params.set("q", q);
                        }
                        const query = params.toString();
                        navigate(query ? `/search?${query}` : "/search");
                    }}
                >
                    <label htmlFor="site-search" className="sr-only">Search products</label>
                    <div className="flex h-11 w-full items-center rounded-full border border-amber-200 bg-white px-4 shadow-inner">
                        <svg className="h-4 w-4 text-amber-700" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                            <path d="m21 21-4.35-4.35m2.35-5.15a7.5 7.5 0 1 1-15 0 7.5 7.5 0 0 1 15 0Z" stroke="currentColor" strokeWidth="2" strokeLinecap="round"/>
                        </svg>
                        <input
                            id="site-search"
                            name="search"
                            type="search"
                            placeholder="Search candles"
                            className="w-full bg-transparent px-3 text-sm text-stone-800 outline-none placeholder:text-stone-400"
                        />
                    </div>
                </form>

                <div className="flex flex-1 items-center justify-end gap-2">
                    {isAuthenticated && (
                        <span className="hidden text-sm font-semibold text-stone-800 sm:inline">
                            Welcome{greetingName ? `, ${greetingName}` : ""}
                        </span>
                    )}

                    <Link
                        to="/cart"
                        className="relative flex h-11 w-11 items-center justify-center rounded-full border border-amber-200 bg-white text-stone-800 shadow-sm transition hover:bg-amber-100"
                        aria-label={cartLineCount > 0 ? `Cart, ${cartLineCount} items` : "Cart"}
                    >
                        <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                            <path d="M6.5 6h14l-1.4 8.4a2 2 0 0 1-2 1.6H9a2 2 0 0 1-2-1.7L5.3 3H3" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"/>
                            <path d="M9 21a1 1 0 1 0 0-2 1 1 0 0 0 0 2Zm8 0a1 1 0 1 0 0-2 1 1 0 0 0 0 2Z" fill="currentColor"/>
                        </svg>
                        {cartLineCount > 0 && (
                            <span className="absolute -right-1 -top-1 flex h-5 min-w-5 items-center justify-center rounded-full bg-stone-900 px-1 text-[11px] font-semibold text-white">
                                {cartLineCount}
                            </span>
                        )}
                    </Link>

                    {isAuthenticated && !isAdmin && (
                        <Link
                            to="/account/orders"
                            className="rounded-md border border-amber-200 bg-white px-3 py-2 text-sm font-semibold text-stone-800 shadow-sm transition hover:bg-amber-100"
                        >
                            Orders
                        </Link>
                    )}

                    <div className="group relative">
                        <button
                            type="button"
                            className="flex h-11 w-11 items-center justify-center rounded-full border border-amber-200 bg-white text-stone-800 shadow-sm transition hover:bg-amber-100 focus:outline-none focus:ring-2 focus:ring-amber-500"
                            aria-label="User menu"
                        >
                            <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                                <path d="M20 21a8 8 0 0 0-16 0m12-13a4 4 0 1 1-8 0 4 4 0 0 1 8 0Z" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"/>
                            </svg>
                        </button>
                        <div className="invisible absolute right-0 mt-3 w-44 rounded-md border border-amber-100 bg-white p-1 opacity-0 shadow-lg transition group-hover:visible group-hover:opacity-100 group-focus-within:visible group-focus-within:opacity-100">
                            <Link to="/my-account" className="block rounded px-3 py-2 text-sm font-medium text-stone-700 hover:bg-amber-50 hover:text-stone-950">
                                Account Settings
                            </Link>
                            {isAuthenticated ? (
                                <button
                                    type="button"
                                    onClick={handleLogout}
                                    className="block w-full rounded px-3 py-2 text-left text-sm font-medium text-stone-700 hover:bg-amber-50 hover:text-stone-950"
                                >
                                    Log out
                                </button>
                            ) : (
                                <Link to="/login" className="block rounded px-3 py-2 text-sm font-medium text-stone-700 hover:bg-amber-50 hover:text-stone-950">
                                    Log in
                                </Link>
                            )}
                        </div>
                    </div>
                </div>
            </nav>
            <form
                className="border-t border-amber-100 px-4 py-3 md:hidden"
                role="search"
                onSubmit={(event) => {
                    event.preventDefault();
                    const form = event.currentTarget;
                    const data = new FormData(form);
                    const q = String(data.get("search") ?? "").trim();
                    const params = new URLSearchParams();
                    if (q) {
                        params.set("q", q);
                    }
                    const query = params.toString();
                    navigate(query ? `/search?${query}` : "/search");
                }}
            >
                <label htmlFor="mobile-site-search" className="sr-only">Search products</label>
                <input
                    id="mobile-site-search"
                    name="search"
                    type="search"
                    placeholder="Search candles"
                    className="w-full rounded-full border border-amber-200 bg-white px-4 py-2 text-sm text-stone-800 outline-none placeholder:text-stone-400 focus:ring-2 focus:ring-amber-500"
                />
            </form>
        </header>
    );
}

export default NavBar;
