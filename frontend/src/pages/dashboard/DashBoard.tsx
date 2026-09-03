/**
 * Authenticated user dashboard.
 *
 * Renders a two-column workspace: a left navigation column (Products, plus an
 * Admin entry shown only when the session authority is ADMIN) and a right
 * account-settings column with Orders, Edit account, and Security links, plus
 * a placeholder panel for payments.
 */
import { Link, useNavigate } from "react-router";
import NavBar from "../../components/NavBar.tsx";
import Footer from "../../components/Footer.tsx";
import PageMeta from "../../seo/PageMeta.tsx";
import { ROUTE_META } from "../../seo/routeMeta.ts";
import { authApi } from "../../auth/api.ts";
import { useAuth } from "../../context/useAuth.ts";

/**
 * A single placeholder account-settings panel.
 *
 * Used for sections whose backend endpoints are not implemented yet, so the
 * panel only communicates intent without performing any request.
 */
interface AccountPanel {
    /** Stable identifier used as the React key. */
    readonly id: string;
    /** Visible panel title. */
    readonly title: string;
    /** Short description of the panel's future behavior. */
    readonly description: string;
}

const ACCOUNT_PANELS: readonly AccountPanel[] = [
    { id: "payments", title: "Payments", description: "Saved payment methods and billing details." },
] as const;

const ADMIN_AUTHORITY = "ADMIN";

/**
 * Renders the authenticated dashboard and handles session logout.
 *
 * @returns The dashboard page element.
 */
function DashBoard() {
    const { authenticatedSession, logout } = useAuth();
    const navigate = useNavigate();
    const isAdmin = authenticatedSession?.authority === ADMIN_AUTHORITY;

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
        <div className="min-h-screen bg-[#fffaf0] text-stone-900">
            <PageMeta title={ROUTE_META.dashboard.title} description={ROUTE_META.dashboard.description} />
            <NavBar />
            <main className="mx-auto max-w-7xl px-4 py-12 sm:px-6 lg:px-8">
                <div className="grid gap-8 lg:grid-cols-[260px_1fr]">
                    <aside className="h-fit rounded-md border border-amber-100 bg-white p-4 shadow-sm">
                        <p className="px-2 text-xs font-semibold uppercase tracking-[0.18em] text-amber-700">
                            Navigation
                        </p>
                        <nav className="mt-3 flex flex-col gap-1">
                            <Link
                                to="/product"
                                className="rounded-md px-3 py-2 text-sm font-semibold text-stone-800 transition hover:bg-amber-100 hover:text-stone-950"
                            >
                                Products
                            </Link>
                            {isAdmin && (
                                <Link
                                    to="/admin"
                                    className="flex items-center justify-between rounded-md px-3 py-2 text-left text-sm font-semibold text-stone-800 transition hover:bg-amber-100 hover:text-stone-950"
                                >
                                    Admin page
                                </Link>
                            )}
                        </nav>
                    </aside>

                    <section className="space-y-6">
                        <div className="flex flex-wrap items-center justify-between gap-4">
                            <div>
                                <h1 className="text-2xl font-semibold text-stone-950">Account settings</h1>
                                <p className="mt-1 text-sm text-stone-600">
                                    Manage your account details and shopping activity.
                                </p>
                            </div>
                            <button
                                type="button"
                                onClick={handleLogout}
                                className="rounded-md bg-stone-900 px-5 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700 focus:outline-none focus:ring-2 focus:ring-amber-500 focus:ring-offset-2 focus:ring-offset-[#fffaf0]"
                            >
                                Log out
                            </button>
                        </div>

                        <div className="grid gap-5 sm:grid-cols-2 xl:grid-cols-3">
                            {!isAdmin && (
                            <article className="flex h-full flex-col rounded-md border border-amber-100 bg-white p-5 shadow-sm">
                                <div className="flex items-center justify-between">
                                    <h2 className="text-base font-semibold text-stone-950">Orders</h2>
                                </div>
                                <p className="mt-2 flex-1 text-sm leading-6 text-stone-600">
                                    Your order history and current order status.
                                </p>
                                <Link
                                    to="/account/orders"
                                    className="mt-4 inline-flex items-center justify-center rounded-md bg-stone-900 px-4 py-2 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700"
                                >
                                    View orders
                                </Link>
                            </article>
                            )}
                            <article className="flex h-full flex-col rounded-md border border-amber-100 bg-white p-5 shadow-sm">
                                <div className="flex items-center justify-between">
                                    <h2 className="text-base font-semibold text-stone-950">
                                        {isAdmin ? "Admin account" : "Edit account"}
                                    </h2>
                                </div>
                                <p className="mt-2 flex-1 text-sm leading-6 text-stone-600">
                                    {isAdmin
                                        ? "Your operator login, role, and two-factor status."
                                        : "Update your profile, email, and password."}
                                </p>
                                <Link
                                    to={isAdmin ? "/account/admin-profile" : "/account/profile"}
                                    className="mt-4 inline-flex items-center justify-center rounded-md bg-stone-900 px-4 py-2 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700"
                                >
                                    {isAdmin ? "View account" : "Edit account"}
                                </Link>
                            </article>
                            <article className="flex h-full flex-col rounded-md border border-amber-100 bg-white p-5 shadow-sm">
                                <div className="flex items-center justify-between">
                                    <h2 className="text-base font-semibold text-stone-950">Security</h2>
                                </div>
                                <p className="mt-2 flex-1 text-sm leading-6 text-stone-600">
                                    Two-factor authentication, recovery codes, and account protection.
                                </p>
                                <Link
                                    to="/account/security"
                                    className="mt-4 inline-flex items-center justify-center rounded-md bg-stone-900 px-4 py-2 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700"
                                >
                                    Manage security
                                </Link>
                            </article>
                            {ACCOUNT_PANELS.map((panel) => (
                                <article
                                    key={panel.id}
                                    className="flex h-full flex-col rounded-md border border-amber-100 bg-white p-5 shadow-sm"
                                >
                                    <div className="flex items-center justify-between">
                                        <h2 className="text-base font-semibold text-stone-950">{panel.title}</h2>
                                        <span className="rounded-full bg-amber-100 px-2 py-0.5 text-[0.625rem] font-semibold uppercase tracking-wide text-amber-700">
                                            Soon
                                        </span>
                                    </div>
                                    <p className="mt-2 flex-1 text-sm leading-6 text-stone-600">{panel.description}</p>
                                    <button
                                        type="button"
                                        disabled
                                        className="mt-4 cursor-not-allowed rounded-md border border-amber-200 bg-[#fffdf7] px-4 py-2 text-sm font-semibold text-stone-400"
                                    >
                                        Coming soon
                                    </button>
                                </article>
                            ))}
                        </div>
                    </section>
                </div>
            </main>
            <Footer />
        </div>
    );
}

export default DashBoard;
