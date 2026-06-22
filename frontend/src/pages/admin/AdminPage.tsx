/**
 * Admin dashboard placeholder.
 *
 * Scaffolds the admin landing area shown to ADMIN-authority sessions after
 * login. It is mounted behind a role-checked PrivateRoute, so reaching this
 * page already implies an authorized session. The management panels are
 * intentionally non-functional until their backend endpoints are implemented.
 */
import { Link, useNavigate } from "react-router";
import NavBar from "../../components/NavBar.tsx";
import Footer from "../../components/Footer.tsx";
import { authApi } from "../../auth/api.ts";
import { useAuth } from "../../context/useAuth.ts";

/**
 * A single placeholder admin management panel.
 */
interface AdminPanel {
    /** Stable identifier used as the React key. */
    readonly id: string;
    /** Visible panel title. */
    readonly title: string;
    /** Short description of the panel's future behavior. */
    readonly description: string;
}

const ADMIN_PANELS: readonly AdminPanel[] = [
    { id: "products", title: "Products", description: "Create, edit, and retire catalog products." },
    { id: "orders", title: "Orders", description: "Review and update customer order status." },
    { id: "users", title: "Users", description: "Manage accounts, roles, and access." },
] as const;

/**
 * Renders the admin landing scaffold and handles session logout.
 *
 * @returns The admin page element.
 */
function AdminPage() {
    const { authenticatedSession, logout } = useAuth();
    const navigate = useNavigate();

    /**
     * Revokes the server session, clears the in-memory session, and returns home.
     */
    async function handleLogout(): Promise<void> {
        await authApi.logout();
        logout();
        navigate("/");
    }

    return (
        <div className="min-h-screen bg-[#fffaf0] text-stone-900">
            <NavBar />
            <main className="mx-auto max-w-7xl px-4 py-12 sm:px-6 lg:px-8">
                <div className="flex flex-wrap items-center justify-between gap-4">
                    <div>
                        <p className="text-sm font-semibold uppercase tracking-[0.18em] text-amber-700">
                            Admin
                        </p>
                        <h1 className="mt-1 text-2xl font-semibold text-stone-950">
                            Welcome{authenticatedSession?.displayName ? `, ${authenticatedSession.displayName}` : ""}
                        </h1>
                        <p className="mt-1 text-sm text-stone-600">
                            Manage the storefront catalog, orders, and accounts.
                        </p>
                    </div>
                    <div className="flex items-center gap-3">
                        <Link
                            to="/"
                            className="rounded-md border border-amber-200 bg-white px-4 py-2 text-sm font-semibold text-stone-800 transition hover:bg-amber-50"
                        >
                            View storefront
                        </Link>
                        <button
                            type="button"
                            onClick={handleLogout}
                            className="rounded-md bg-stone-900 px-5 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700 focus:outline-none focus:ring-2 focus:ring-amber-500 focus:ring-offset-2 focus:ring-offset-[#fffaf0]"
                        >
                            Log out
                        </button>
                    </div>
                </div>

                <div className="mt-8 grid gap-5 sm:grid-cols-2 xl:grid-cols-3">
                    {ADMIN_PANELS.map((panel) => (
                        <article
                            key={panel.id}
                            className="flex h-full flex-col rounded-md border border-amber-100 bg-white p-5 shadow-sm"
                        >
                            <div className="flex items-center justify-between">
                                <h2 className="text-base font-semibold text-stone-950">{panel.title}</h2>
                                <span className="rounded-full bg-amber-100 px-2 py-0.5 text-[10px] font-semibold uppercase tracking-wide text-amber-700">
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
            </main>
            <Footer />
        </div>
    );
}

export default AdminPage;
