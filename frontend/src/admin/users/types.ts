/**
 * Admin user-directory API types.
 *
 * List and detail payloads match OpenAPI `AdminUser*` schemas. Email is the
 * plaintext login identifier; decrypted profile and address PII is never included.
 */
import type { ErrorResponse } from "../../auth/types.ts";

/** Roles that can be assigned to a registered account. */
export const ASSIGNABLE_ROLES = ["ADMIN", "USER"] as const;

/** Role filter and assignment values accepted by `/api/admin/users`. */
export type AssignableRole = (typeof ASSIGNABLE_ROLES)[number];

/** Account-status filter accepted by the list endpoint. */
export const USER_STATUS_FILTERS = ["active", "deleted"] as const;

/** `active` means `deletedAt` is null; `deleted` means a soft-deleted account. */
export type UserStatusFilter = (typeof USER_STATUS_FILTERS)[number];

/** RFC 9457 problem code when a role change would leave the platform without an ADMIN. */
export const LAST_ADMIN_REMOVAL_CODE = "LAST_ADMIN_REMOVAL";

/**
 * One row in the admin user directory.
 *
 * Email is the login identifier, not decrypted profile PII.
 */
export type AdminUserSummary = {
    id: string;
    email: string;
    username: string | null;
    role: string;
    createdAt: string;
    active: boolean;
};

/**
 * Paged admin user list. Does not include decrypted profile or address fields.
 */
export type AdminUserListResponse = {
    items: AdminUserSummary[];
    page: number;
    size: number;
    totalItems: number;
    totalPages: number;
};

/**
 * Admin user detail for support. Profile and address PII is omitted.
 */
export type AdminUserDetail = {
    id: string;
    email: string;
    username: string | null;
    role: string;
    createdAt: string;
    deletedAt: string | null;
    active: boolean;
    twoFactorEnabled: boolean;
};

/** Query parameters for the paged user directory. */
export type AdminUserListParams = {
    role?: AssignableRole | "";
    status?: UserStatusFilter | "";
    page?: number;
    size?: number;
};

/** Body for `PATCH /api/admin/users/{userId}`. */
export type AdminUserPatchRequest = {
    role: AssignableRole;
};

export type AdminUserListResult = AdminUserListResponse | ErrorResponse;
export type AdminUserResult = AdminUserDetail | ErrorResponse;

/**
 * Type guard for admin user API errors.
 *
 * @param result - A list, detail, or error payload.
 * @returns True when the payload is an {@link ErrorResponse}.
 */
export function isAdminUserError(
    result: AdminUserListResult | AdminUserResult | ErrorResponse,
): result is ErrorResponse {
    return (
        typeof result === "object" &&
        result !== null &&
        "kind" in result &&
        (result as { kind?: string }).kind === "error"
    );
}

/**
 * Whether `role` is an assignable registered-account role.
 *
 * @param role - Raw query or form value.
 * @returns True when the value is `ADMIN` or `USER`.
 */
export function isAssignableRole(role: string): role is AssignableRole {
    return (ASSIGNABLE_ROLES as readonly string[]).includes(role);
}

/**
 * Whether `status` is a supported directory filter.
 *
 * @param status - Raw query value.
 * @returns True when the value is `active` or `deleted`.
 */
export function isUserStatusFilter(status: string): status is UserStatusFilter {
    return (USER_STATUS_FILTERS as readonly string[]).includes(status);
}
