/**
 * Admin user detail for support: identity, role, and 2FA status.
 *
 * Does not render decrypted profile or address PII. Role changes require
 * confirmation and refuse `LAST_ADMIN_REMOVAL` without mutating the record.
 */
import { useEffect, useState } from "react";
import { Link, useParams } from "react-router";
import NavBar from "../../../components/NavBar.tsx";
import Footer from "../../../components/Footer.tsx";
import PageMeta from "../../../seo/PageMeta.tsx";
import { ROUTE_META } from "../../../seo/routeMeta.ts";
import { useAuth } from "../../../context/useAuth.ts";
import { adminUserApi } from "../../../admin/users/api.ts";
import {
    ASSIGNABLE_ROLES,
    isAdminUserError,
    isAssignableRole,
    type AdminUserDetail,
    type AssignableRole,
} from "../../../admin/users/types.ts";
import AdminTwoFactorEnrollmentBanner from "../../../admin/AdminTwoFactorEnrollmentBanner.tsx";
import { isAdminTwoFactorRequiredError } from "../../../admin/adminApiErrors.ts";

const ROLE_LABELS: Record<AssignableRole, string> = {
    ADMIN: "Admin",
    USER: "User",
};

/**
 * Asks for confirmation before a privilege change.
 *
 * @param email - Target login identifier shown in the prompt.
 * @param nextRole - Role that would be assigned.
 * @returns True when the admin confirmed.
 */
function confirmRoleChange(email: string, nextRole: AssignableRole): boolean {
    if (nextRole === "ADMIN") {
        return window.confirm(
            `Grant ADMIN to ${email}? They will be able to manage the store, and their current sessions will be revoked.`,
        );
    }
    return window.confirm(
        `Change ${email} to USER? They will lose admin access, and their current sessions will be revoked.`,
    );
}

/**
 * Renders one registered account for admin support.
 */
function AdminUserDetailPage() {
    const { userId } = useParams<{ userId: string }>();
    const { authenticatedSession } = useAuth();
    const accessToken = authenticatedSession?.accessToken ?? "";

    const [user, setUser] = useState<AdminUserDetail | null>(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);
    const [adminTwoFactorRequired, setAdminTwoFactorRequired] = useState(false);
    const [busy, setBusy] = useState(false);

    useEffect(() => {
        if (!accessToken || !userId) {
            return;
        }
        let cancelled = false;

        async function load(): Promise<void> {
            setLoading(true);
            setError(null);
            setAdminTwoFactorRequired(false);
            const result = await adminUserApi.getUser(accessToken, userId as string);
            if (cancelled) {
                return;
            }
            if (isAdminUserError(result)) {
                setAdminTwoFactorRequired(isAdminTwoFactorRequiredError(result));
                setError(result.code === 404 ? "User not found" : result.message);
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
    }, [accessToken, userId]);

    async function handleRoleChange(nextRole: AssignableRole): Promise<void> {
        if (!accessToken || !userId || !user || nextRole === user.role || busy) {
            return;
        }
        if (!confirmRoleChange(user.email, nextRole)) {
            return;
        }
        setBusy(true);
        setError(null);
        const result = await adminUserApi.patchUser(accessToken, userId, { role: nextRole });
        setBusy(false);
        if (isAdminUserError(result)) {
            if (isAdminTwoFactorRequiredError(result)) {
                setAdminTwoFactorRequired(true);
            }
            setError(result.message);
            return;
        }
        setUser(result);
    }

    const assignable = user !== null && user.active && isAssignableRole(user.role);

    return (
        <div className="min-h-screen bg-[#fffaf0] text-stone-900">
            <PageMeta title={ROUTE_META.adminUserDetail.title} description={ROUTE_META.adminUserDetail.description} />
            <NavBar />
            <main className="mx-auto max-w-3xl px-4 py-10 sm:px-6 lg:px-8">
                <Link
                    to="/admin/users"
                    className="text-sm font-semibold text-amber-800 underline-offset-2 hover:underline"
                >
                    ← Back to users
                </Link>
                <h1 className="mt-4 text-3xl font-semibold text-stone-950">Account</h1>
                {loading && <p className="mt-10 text-sm text-stone-600">Loading user…</p>}
                {adminTwoFactorRequired && (
                    <div className="mt-8">
                        <AdminTwoFactorEnrollmentBanner />
                    </div>
                )}
                {error && !adminTwoFactorRequired && (
                    <div className="mt-8 rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
                        {error}
                    </div>
                )}
                {user && (
                    <section className="mt-8 space-y-6 rounded-md border border-amber-100 bg-white p-6 shadow-sm">
                        <dl className="grid gap-4 sm:grid-cols-2">
                            <div>
                                <dt className="text-xs font-semibold uppercase tracking-wide text-stone-500">Email</dt>
                                <dd className="mt-1 text-sm text-stone-900">{user.email}</dd>
                            </div>
                            <div>
                                <dt className="text-xs font-semibold uppercase tracking-wide text-stone-500">
                                    Username
                                </dt>
                                <dd className="mt-1 text-sm text-stone-900">{user.username || "—"}</dd>
                            </div>
                            <div>
                                <dt className="text-xs font-semibold uppercase tracking-wide text-stone-500">
                                    Created
                                </dt>
                                <dd className="mt-1 text-sm text-stone-900">
                                    {user.createdAt ? new Date(user.createdAt).toLocaleString() : "—"}
                                </dd>
                            </div>
                            <div>
                                <dt className="text-xs font-semibold uppercase tracking-wide text-stone-500">
                                    Status
                                </dt>
                                <dd className="mt-1 text-sm text-stone-900">{user.active ? "Active" : "Deleted"}</dd>
                            </div>
                            <div>
                                <dt className="text-xs font-semibold uppercase tracking-wide text-stone-500">
                                    Two-factor authentication
                                </dt>
                                <dd className="mt-1 text-sm text-stone-900">
                                    {user.twoFactorEnabled ? "Enabled" : "Not enabled"}
                                </dd>
                            </div>
                            {user.deletedAt && (
                                <div>
                                    <dt className="text-xs font-semibold uppercase tracking-wide text-stone-500">
                                        Deleted
                                    </dt>
                                    <dd className="mt-1 text-sm text-stone-900">
                                        {new Date(user.deletedAt).toLocaleString()}
                                    </dd>
                                </div>
                            )}
                        </dl>

                        <div>
                            <label htmlFor="role" className="block text-sm font-semibold text-stone-800">
                                Role
                            </label>
                            {assignable ? (
                                <select
                                    id="role"
                                    value={user.role}
                                    disabled={busy}
                                    key={`${user.id}-${user.role}`}
                                    onChange={(event) => {
                                        const next = event.target.value;
                                        if (isAssignableRole(next)) {
                                            void handleRoleChange(next);
                                        }
                                    }}
                                    className="mt-2 w-full max-w-xs rounded-md border border-amber-200 bg-white px-3 py-2 text-sm text-stone-800 shadow-sm focus:border-amber-400 focus:outline-none focus:ring-2 focus:ring-amber-500/30"
                                >
                                    {ASSIGNABLE_ROLES.map((value) => (
                                        <option key={value} value={value}>
                                            {ROLE_LABELS[value]}
                                        </option>
                                    ))}
                                </select>
                            ) : (
                                <p className="mt-2 text-sm text-stone-900">{user.role || "—"}</p>
                            )}
                            <p className="mt-2 text-xs text-stone-500">
                                Changing a role revokes that account&apos;s refresh tokens immediately.
                            </p>
                        </div>
                    </section>
                )}
            </main>
            <Footer />
        </div>
    );
}

export default AdminUserDetailPage;
