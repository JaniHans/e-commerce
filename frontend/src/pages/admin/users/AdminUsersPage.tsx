/**
 * Admin directory of registered accounts.
 *
 * Paged table with role and status filters. Role changes require confirmation
 * and surface `LAST_ADMIN_REMOVAL` without mutating the row.
 */
import { useCallback, useEffect, useMemo, useState } from "react";
import { Link, useSearchParams } from "react-router";
import NavBar from "../../../components/NavBar.tsx";
import Footer from "../../../components/Footer.tsx";
import PageMeta from "../../../seo/PageMeta.tsx";
import { ROUTE_META } from "../../../seo/routeMeta.ts";
import { useAuth } from "../../../context/useAuth.ts";
import { adminUserApi } from "../../../admin/users/api.ts";
import {
    ASSIGNABLE_ROLES,
    LAST_ADMIN_REMOVAL_CODE,
    USER_STATUS_FILTERS,
    isAdminUserError,
    isAssignableRole,
    isUserStatusFilter,
    type AdminUserSummary,
    type AssignableRole,
    type UserStatusFilter,
} from "../../../admin/users/types.ts";
import AdminTwoFactorEnrollmentBanner from "../../../admin/AdminTwoFactorEnrollmentBanner.tsx";
import { isAdminTwoFactorRequiredError } from "../../../admin/adminApiErrors.ts";

const DEFAULT_PAGE_SIZE = 20;

const ROLE_LABELS: Record<AssignableRole, string> = {
    ADMIN: "Admin",
    USER: "User",
};

const STATUS_LABELS: Record<UserStatusFilter, string> = {
    active: "Active",
    deleted: "Deleted",
};

/**
 * Reads list filters from the URL.
 *
 * @param params - Current search params.
 * @returns Sanitized role, status, and page.
 */
function parseSearchParams(params: URLSearchParams): {
    role: AssignableRole | "";
    status: UserStatusFilter | "";
    page: number;
} {
    const roleRaw = params.get("role") ?? "";
    const role: AssignableRole | "" = isAssignableRole(roleRaw) ? roleRaw : "";
    const statusRaw = params.get("status") ?? "";
    const status: UserStatusFilter | "" = isUserStatusFilter(statusRaw) ? statusRaw : "";
    const pageRaw = Number(params.get("page") ?? "0");
    const page = Number.isFinite(pageRaw) && pageRaw >= 0 ? Math.floor(pageRaw) : 0;
    return { role, status, page };
}

/**
 * Builds search params, omitting defaults so the URL stays short.
 *
 * @param role - Role filter or empty for all.
 * @param status - Status filter or empty for all.
 * @param page - Zero-based page index.
 * @returns URLSearchParams for the list.
 */
function buildSearchParams(
    role: AssignableRole | "",
    status: UserStatusFilter | "",
    page: number,
): URLSearchParams {
    const next = new URLSearchParams();
    if (role) {
        next.set("role", role);
    }
    if (status) {
        next.set("status", status);
    }
    if (page > 0) {
        next.set("page", String(page));
    }
    return next;
}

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
 * Renders the admin user directory.
 */
function AdminUsersPage() {
    const [searchParams, setSearchParams] = useSearchParams();
    const { authenticatedSession } = useAuth();
    const accessToken = authenticatedSession?.accessToken ?? "";
    const parsed = useMemo(() => parseSearchParams(searchParams), [searchParams]);

    const [draftRole, setDraftRole] = useState<AssignableRole | "">(parsed.role);
    const [draftStatus, setDraftStatus] = useState<UserStatusFilter | "">(parsed.status);
    const [users, setUsers] = useState<AdminUserSummary[]>([]);
    const [totalPages, setTotalPages] = useState(0);
    const [totalItems, setTotalItems] = useState(0);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);
    const [adminTwoFactorRequired, setAdminTwoFactorRequired] = useState(false);
    const [updatingId, setUpdatingId] = useState<string | null>(null);

    const syncUrl = useCallback(
        (nextRole: AssignableRole | "", nextStatus: UserStatusFilter | "", nextPage: number) => {
            setSearchParams(buildSearchParams(nextRole, nextStatus, nextPage), { replace: true });
        },
        [setSearchParams],
    );

    function handleApplyFilters(): void {
        syncUrl(draftRole, draftStatus, 0);
    }

    function handleClearFilters(): void {
        setDraftRole("");
        setDraftStatus("");
        syncUrl("", "", 0);
    }

    useEffect(() => {
        if (!accessToken) {
            return;
        }
        let cancelled = false;

        async function loadUsers(): Promise<void> {
            const result = await adminUserApi.listUsers(accessToken, {
                role: parsed.role || undefined,
                status: parsed.status || undefined,
                page: parsed.page,
                size: DEFAULT_PAGE_SIZE,
            });
            if (cancelled) {
                return;
            }
            if (isAdminUserError(result)) {
                setAdminTwoFactorRequired(isAdminTwoFactorRequiredError(result));
                setError(result.message);
                setUsers([]);
                setTotalPages(0);
                setTotalItems(0);
            } else {
                setError(null);
                setAdminTwoFactorRequired(false);
                setUsers(result.items);
                setTotalPages(result.totalPages);
                setTotalItems(result.totalItems);
            }
            setLoading(false);
        }

        void loadUsers();
        return () => {
            cancelled = true;
        };
    }, [accessToken, parsed.role, parsed.status, parsed.page]);

    async function handleRoleChange(user: AdminUserSummary, nextRole: AssignableRole): Promise<void> {
        if (nextRole === user.role || !accessToken) {
            return;
        }
        if (!confirmRoleChange(user.email, nextRole)) {
            return;
        }
        setUpdatingId(user.id);
        setError(null);
        const result = await adminUserApi.patchUser(accessToken, user.id, { role: nextRole });
        setUpdatingId(null);
        if (isAdminUserError(result)) {
            if (result.problemCode === LAST_ADMIN_REMOVAL_CODE) {
                setError(result.message);
                return;
            }
            setAdminTwoFactorRequired(isAdminTwoFactorRequiredError(result));
            setError(result.message);
            return;
        }
        setUsers((current) =>
            current.map((row) => (row.id === result.id ? { ...row, role: result.role } : row)),
        );
    }

    return (
        <div className="min-h-screen bg-[#fffaf0] text-stone-900">
            <PageMeta title={ROUTE_META.adminUsers.title} description={ROUTE_META.adminUsers.description} />
            <NavBar />
            <main className="mx-auto max-w-7xl px-4 py-10 sm:px-6 lg:px-8">
                <Link
                    to="/admin"
                    className="text-sm font-semibold text-amber-800 underline-offset-2 hover:underline"
                >
                    ← Back to admin
                </Link>
                <p className="mt-4 text-sm font-semibold uppercase tracking-[0.18em] text-amber-700">Admin</p>
                <h1 className="mt-1 text-3xl font-semibold text-stone-950">Users</h1>
                <p className="mt-2 max-w-2xl text-sm text-stone-600">
                    Registered accounts only. Email is the login identifier; profile and address details are not shown.
                </p>

                <div className="mt-8 grid gap-8 lg:grid-cols-[260px_1fr]">
                    <aside className="h-fit rounded-md border border-amber-100 bg-white p-5 shadow-sm">
                        <div className="flex items-center justify-between gap-2">
                            <h2 className="text-sm font-semibold uppercase tracking-[0.14em] text-amber-700">
                                Filters
                            </h2>
                            <button
                                type="button"
                                onClick={handleClearFilters}
                                className="text-xs font-semibold text-stone-600 underline-offset-2 hover:underline"
                            >
                                Clear
                            </button>
                        </div>
                        <label className="mt-5 block text-sm text-stone-700">
                            <span className="font-semibold">Role</span>
                            <select
                                value={draftRole}
                                onChange={(event) => {
                                    const next = event.target.value;
                                    setDraftRole(isAssignableRole(next) ? next : "");
                                }}
                                className="mt-1 w-full rounded-md border border-amber-200 bg-white px-3 py-2 text-sm text-stone-800 shadow-sm focus:border-amber-400 focus:outline-none focus:ring-2 focus:ring-amber-500/30"
                            >
                                <option value="">All roles</option>
                                {ASSIGNABLE_ROLES.map((value) => (
                                    <option key={value} value={value}>
                                        {ROLE_LABELS[value]}
                                    </option>
                                ))}
                            </select>
                        </label>
                        <label className="mt-5 block text-sm text-stone-700">
                            <span className="font-semibold">Status</span>
                            <select
                                value={draftStatus}
                                onChange={(event) => {
                                    const next = event.target.value;
                                    setDraftStatus(isUserStatusFilter(next) ? next : "");
                                }}
                                className="mt-1 w-full rounded-md border border-amber-200 bg-white px-3 py-2 text-sm text-stone-800 shadow-sm focus:border-amber-400 focus:outline-none focus:ring-2 focus:ring-amber-500/30"
                            >
                                <option value="">All statuses</option>
                                {USER_STATUS_FILTERS.map((value) => (
                                    <option key={value} value={value}>
                                        {STATUS_LABELS[value]}
                                    </option>
                                ))}
                            </select>
                        </label>
                        <button
                            type="button"
                            onClick={handleApplyFilters}
                            className="mt-5 w-full rounded-md bg-stone-900 px-4 py-2 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700"
                        >
                            Apply
                        </button>
                    </aside>

                    <section>
                        <p className="mb-4 text-sm text-stone-600">
                            {loading ? "Loading…" : `${totalItems} account${totalItems === 1 ? "" : "s"}`}
                        </p>
                        {adminTwoFactorRequired && (
                            <div className="mb-4">
                                <AdminTwoFactorEnrollmentBanner />
                            </div>
                        )}
                        {error && !adminTwoFactorRequired && (
                            <div className="mb-4 rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
                                {error}
                            </div>
                        )}
                        {!loading && !error && users.length === 0 && (
                            <p className="rounded-md border border-amber-100 bg-white px-6 py-12 text-center text-sm text-stone-600">
                                No accounts match these filters.
                            </p>
                        )}
                        {users.length > 0 && (
                            <div className="overflow-x-auto rounded-md border border-amber-100 bg-white shadow-sm">
                                <table className="min-w-full text-left text-sm">
                                    <thead className="bg-[#fffdf7] text-xs uppercase tracking-wide text-stone-500">
                                        <tr>
                                            <th className="px-4 py-3">Email</th>
                                            <th className="px-4 py-3">Username</th>
                                            <th className="px-4 py-3">Role</th>
                                            <th className="px-4 py-3">Created</th>
                                            <th className="px-4 py-3">Status</th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        {users.map((user) => (
                                            <tr key={user.id} className="border-t border-amber-100">
                                                <td className="px-4 py-3">
                                                    <Link
                                                        to={`/admin/users/${user.id}`}
                                                        className="font-semibold text-amber-800 underline-offset-2 hover:underline"
                                                    >
                                                        {user.email}
                                                    </Link>
                                                </td>
                                                <td className="px-4 py-3">{user.username || "—"}</td>
                                                <td className="px-4 py-3">
                                                    {user.active && isAssignableRole(user.role) ? (
                                                        <select
                                                            aria-label={`Role for ${user.email}`}
                                                            value={user.role}
                                                            disabled={updatingId === user.id}
                                                            key={`${user.id}-${user.role}`}
                                                            onChange={(event) => {
                                                                const next = event.target.value;
                                                                if (isAssignableRole(next)) {
                                                                    void handleRoleChange(user, next);
                                                                }
                                                            }}
                                                            className="rounded-md border border-amber-200 bg-white px-2 py-1 text-sm text-stone-800"
                                                        >
                                                            {ASSIGNABLE_ROLES.map((value) => (
                                                                <option key={value} value={value}>
                                                                    {ROLE_LABELS[value]}
                                                                </option>
                                                            ))}
                                                        </select>
                                                    ) : (
                                                        <span>{user.role || "—"}</span>
                                                    )}
                                                </td>
                                                <td className="px-4 py-3">
                                                    {user.createdAt
                                                        ? new Date(user.createdAt).toLocaleString()
                                                        : "—"}
                                                </td>
                                                <td className="px-4 py-3">{user.active ? "Active" : "Deleted"}</td>
                                            </tr>
                                        ))}
                                    </tbody>
                                </table>
                            </div>
                        )}
                        {totalPages > 1 && (
                            <div className="mt-4 flex justify-between gap-3">
                                <button
                                    type="button"
                                    disabled={parsed.page <= 0}
                                    onClick={() => {
                                        syncUrl(parsed.role, parsed.status, parsed.page - 1);
                                    }}
                                    className="rounded-md border border-amber-200 bg-white px-4 py-2 text-sm font-semibold disabled:text-stone-400"
                                >
                                    Previous
                                </button>
                                <button
                                    type="button"
                                    disabled={parsed.page + 1 >= totalPages}
                                    onClick={() => {
                                        syncUrl(parsed.role, parsed.status, parsed.page + 1);
                                    }}
                                    className="rounded-md border border-amber-200 bg-white px-4 py-2 text-sm font-semibold disabled:text-stone-400"
                                >
                                    Next
                                </button>
                            </div>
                        )}
                    </section>
                </div>
            </main>
            <Footer />
        </div>
    );
}

export default AdminUsersPage;
