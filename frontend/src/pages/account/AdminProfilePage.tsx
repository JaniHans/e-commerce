/**
 * ADMIN account identity page.
 *
 * Shopper `/account/profile` calls `/api/profile`, which is USER-only. This
 * page loads the acting admin via `GET /api/admin/users/{id}` and never asks
 * for decrypted name or address PII.
 */
import { useEffect, useState } from "react";
import { Link, Navigate } from "react-router";
import NavBar from "../../components/NavBar.tsx";
import Footer from "../../components/Footer.tsx";
import PageMeta from "../../seo/PageMeta.tsx";
import { ROUTE_META } from "../../seo/routeMeta.ts";
import { useAuth } from "../../context/useAuth.ts";
import { adminUserApi } from "../../admin/users/api.ts";
import { isAdminUserError, type AdminUserDetail } from "../../admin/users/types.ts";
import AdminTwoFactorEnrollmentBanner from "../../admin/AdminTwoFactorEnrollmentBanner.tsx";
import { isAdminTwoFactorRequiredError } from "../../admin/adminApiErrors.ts";

const ADMIN_AUTHORITY = "ADMIN";

/**
 * Renders the signed-in admin's own account identity.
 */
function AdminProfilePage() {
    const { authenticatedSession } = useAuth();
    const accessToken = authenticatedSession?.accessToken ?? "";
    const userId = authenticatedSession?.id ?? "";
    const isAdmin = authenticatedSession?.authority === ADMIN_AUTHORITY;

    const [user, setUser] = useState<AdminUserDetail | null>(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);
    const [adminTwoFactorRequired, setAdminTwoFactorRequired] = useState(false);

    useEffect(() => {
        if (!isAdmin || !accessToken || !userId) {
            return;
        }
        let cancelled = false;

        async function load(): Promise<void> {
            const result = await adminUserApi.getUser(accessToken, userId);
            if (cancelled) {
                return;
            }
            if (isAdminUserError(result)) {
                setAdminTwoFactorRequired(isAdminTwoFactorRequiredError(result));
                if (!isAdminTwoFactorRequiredError(result)) {
                    setError(result.message);
                }
                setUser(null);
            } else {
                setUser(result);
            }
            setLoading(false);
        }

        void load();
        return () => {
            cancelled = true;
        };
    }, [accessToken, isAdmin, userId]);

    if (!isAdmin) {
        return <Navigate to="/account/profile" replace />;
    }

    const loginLabel = user?.email || authenticatedSession?.displayName?.trim() || "—";

    return (
        <div className="min-h-screen bg-[#fffaf0] text-stone-900">
            <PageMeta title={ROUTE_META.adminProfile.title} description={ROUTE_META.adminProfile.description} />
            <NavBar />
            <main className="mx-auto max-w-3xl px-4 py-10 sm:px-6 lg:px-8">
                <header className="mb-8">
                    <p className="text-sm font-semibold uppercase tracking-[0.18em] text-amber-700">
                        Admin
                    </p>
                    <h1 className="mt-1 text-3xl font-semibold text-stone-950">Admin account</h1>
                    <p className="mt-2 max-w-2xl text-sm text-stone-600">
                        This is your operator identity. Name, phone, and shipping address belong to
                        shopper profiles and are not stored here.
                    </p>
                    <Link
                        to="/my-account"
                        className="mt-3 inline-block text-sm font-semibold text-amber-800 underline-offset-2 hover:underline"
                    >
                        Back to account
                    </Link>
                </header>

                {adminTwoFactorRequired && (
                    <div className="mb-6">
                        <AdminTwoFactorEnrollmentBanner />
                    </div>
                )}

                {loading && <p className="text-sm text-stone-600">Loading…</p>}

                {error && (
                    <div className="mb-4 rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
                        {error}
                    </div>
                )}

                {!loading && (
                    <section className="space-y-6 rounded-md border border-amber-100 bg-white p-6 shadow-sm">
                        <dl className="grid gap-4 sm:grid-cols-2">
                            <div>
                                <dt className="text-xs font-semibold uppercase tracking-wide text-stone-500">
                                    Login
                                </dt>
                                <dd className="mt-1 text-sm text-stone-900">{loginLabel}</dd>
                            </div>
                            <div>
                                <dt className="text-xs font-semibold uppercase tracking-wide text-stone-500">
                                    Username
                                </dt>
                                <dd className="mt-1 text-sm text-stone-900">{user?.username || "—"}</dd>
                            </div>
                            <div>
                                <dt className="text-xs font-semibold uppercase tracking-wide text-stone-500">
                                    Role
                                </dt>
                                <dd className="mt-1 text-sm text-stone-900">{user?.role || ADMIN_AUTHORITY}</dd>
                            </div>
                            <div>
                                <dt className="text-xs font-semibold uppercase tracking-wide text-stone-500">
                                    Status
                                </dt>
                                <dd className="mt-1 text-sm text-stone-900">
                                    {user ? (user.active ? "Active" : "Deleted") : "—"}
                                </dd>
                            </div>
                            <div>
                                <dt className="text-xs font-semibold uppercase tracking-wide text-stone-500">
                                    Created
                                </dt>
                                <dd className="mt-1 text-sm text-stone-900">
                                    {user?.createdAt ? new Date(user.createdAt).toLocaleString() : "—"}
                                </dd>
                            </div>
                            <div>
                                <dt className="text-xs font-semibold uppercase tracking-wide text-stone-500">
                                    Two-factor authentication
                                </dt>
                                <dd className="mt-1 text-sm text-stone-900">
                                    {user
                                        ? user.twoFactorEnabled
                                            ? "Enabled"
                                            : "Not enabled"
                                        : adminTwoFactorRequired
                                          ? "Enrollment required"
                                          : "—"}
                                </dd>
                            </div>
                        </dl>
                        <Link
                            to="/account/security"
                            className="inline-flex items-center justify-center rounded-md bg-stone-900 px-4 py-2 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700"
                        >
                            Manage security
                        </Link>
                    </section>
                )}
            </main>
            <Footer />
        </div>
    );
}

export default AdminProfilePage;
