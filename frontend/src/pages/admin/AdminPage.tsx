/**
 * Admin dashboard landing.
 *
 * Mounted behind a role-checked PrivateRoute. The Products, orders, and users
 * panels link to their management UIs.
 */
import { Link, useNavigate } from "react-router";
import NavBar from "../../components/NavBar.tsx";
import Footer from "../../components/Footer.tsx";
import PageMeta from "../../seo/PageMeta.tsx";
import { ROUTE_META } from "../../seo/routeMeta.ts";
import { authApi } from "../../auth/api.ts";
import { useAuth } from "../../context/useAuth.ts";
import { greetingFirstName } from "../../auth/greetingName.ts";
import AdminTwoFactorEnrollmentBanner from "../../admin/AdminTwoFactorEnrollmentBanner.tsx";

/**
 * A single admin management panel.
 */
interface AdminPanel {
    readonly id: string;
    readonly title: string;
    readonly description: string;
    readonly href?: string;
}

const ADMIN_PANELS: readonly AdminPanel[] = [
    {
        id: "products",
        title: "Products",
        description: "Create, edit, and soft-delete catalog products.",
        href: "/admin/products",
    },
    {
        id: "orders",
        title: "Orders",
        description: "Review and update customer order status.",
        href: "/admin/orders",
    },
    { id: "users", title: "Users", description: "Manage accounts, roles, and access.", href: "/admin/users" },
] as const;

/**
 * Renders the admin landing page and handles session logout.
 */
function AdminPage() {
    const { authenticatedSession, logout } = useAuth();
    const navigate = useNavigate();
    const greetingName = greetingFirstName(authenticatedSession?.displayName);

    async function handleLogout(): Promise<void> {
        await authApi.logout();
        logout();
        navigate("/");
    }

    return (
        <div className="min-h-screen bg-[#fffaf0] text-stone-900">
            <PageMeta title={ROUTE_META.admin.title} description={ROUTE_META.admin.description} />
            <NavBar />
            <main className="mx-auto max-w-7xl px-4 py-12 sm:px-6 lg:px-8">
                {authenticatedSession?.adminTwoFactorEnrollmentRequired && (
                    <div className="mb-6">
                        <AdminTwoFactorEnrollmentBanner />
                    </div>
                )}
                <div className="flex flex-wrap items-center justify-between gap-4">
                    <div>
                        <p className="text-sm font-semibold uppercase tracking-[0.18em] text-amber-700">
                            Admin
                        </p>
                        <h1 className="mt-1 text-2xl font-semibold text-stone-950">
                            Welcome{greetingName ? `, ${greetingName}` : ""}
                        </h1>
                        <p className="mt-1 text-sm text-stone-600">
                            Manage the storefront catalog, orders, and accounts.
                        </p>
                    </div>
                    <div className="flex items-center gap-3">
                        <Link
                            to="/account/admin-profile"
                            className="rounded-md border border-amber-200 bg-white px-4 py-2 text-sm font-semibold text-stone-800 transition hover:bg-amber-50"
                        >
                            Your account
                        </Link>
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
                                {!panel.href && (
                                    <span className="rounded-full bg-amber-100 px-2 py-0.5 text-[0.625rem] font-semibold uppercase tracking-wide text-amber-700">
                                        Soon
                                    </span>
                                )}
                            </div>
                            <p className="mt-2 flex-1 text-sm leading-6 text-stone-600">{panel.description}</p>
                            {panel.href ? (
                                <Link
                                    to={panel.href}
                                    className="mt-4 inline-flex items-center justify-center rounded-md bg-stone-900 px-4 py-2 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700"
                                >
                                    Open
                                </Link>
                            ) : (
                                <button
                                    type="button"
                                    disabled
                                    className="mt-4 cursor-not-allowed rounded-md border border-amber-200 bg-[#fffdf7] px-4 py-2 text-sm font-semibold text-stone-400"
                                >
                                    Coming soon
                                </button>
                            )}
                        </article>
                    ))}
                </div>
            </main>
            <Footer />
        </div>
    );
}

export default AdminPage;
