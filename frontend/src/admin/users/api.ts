/**
 * ADMIN user-directory API client (JWT with ADMIN authority required).
 *
 * List projections never request decrypted profile or address fields. Role
 * changes go through `PATCH /admin/users/{userId}` and may return
 * `409 LAST_ADMIN_REMOVAL`.
 */
import axios, { type AxiosResponse } from "axios";
import { httpClient } from "../../axios/httpClient.ts";
import type { ErrorResponse } from "../../auth/types.ts";
import type {
    AdminUserDetail,
    AdminUserListParams,
    AdminUserListResponse,
    AdminUserListResult,
    AdminUserPatchRequest,
    AdminUserResult,
    AdminUserSummary,
} from "./types.ts";

const MAX_PAGE_SIZE = 50;

/**
 * Builds an Authorization header for admin user endpoints.
 *
 * @param accessToken - In-memory bearer token from the current session.
 * @returns Axios request config carrying the Authorization header.
 */
function bearer(accessToken: string): { headers: { Authorization: string } } {
    return { headers: { Authorization: `Bearer ${accessToken}` } };
}

/**
 * Maps list filters onto query parameters, clamping page and size.
 *
 * @param params - Optional role, status, page, and size.
 * @returns Query object accepted by axios.
 */
function toQueryParams(params: AdminUserListParams = {}): Record<string, string | number> {
    const query: Record<string, string | number> = {};
    if (params.role) {
        query.role = params.role;
    }
    if (params.status) {
        query.status = params.status;
    }
    if (params.page !== undefined) {
        query.page = Math.max(0, params.page);
    }
    if (params.size !== undefined) {
        query.size = Math.min(MAX_PAGE_SIZE, Math.max(1, params.size));
    }
    return query;
}

/**
 * Normalizes a list row so UUID and flags are stable for rendering.
 *
 * @param raw - Server summary payload.
 * @returns Client summary with string id and boolean active flag.
 */
function normalizeSummary(raw: AdminUserSummary): AdminUserSummary {
    return {
        ...raw,
        id: String(raw.id),
        username: raw.username ?? null,
        role: raw.role ?? "",
        active: Boolean(raw.active),
    };
}

/**
 * Normalizes a detail payload for the support screen.
 *
 * @param raw - Server detail payload.
 * @returns Client detail with string id and boolean flags.
 */
function normalizeDetail(raw: AdminUserDetail): AdminUserDetail {
    return {
        ...raw,
        id: String(raw.id),
        username: raw.username ?? null,
        role: raw.role ?? "",
        deletedAt: raw.deletedAt ?? null,
        active: Boolean(raw.active),
        twoFactorEnabled: Boolean(raw.twoFactorEnabled),
    };
}

/**
 * Type-safe client for `/api/admin/users`.
 */
class AdminUserApi {
    /**
     * Resolves a pending axios request into a mapped success value or a
     * normalized {@link ErrorResponse}.
     *
     * @param call - Pending axios request for the endpoint.
     * @param onSuccess - Maps the response body into the endpoint success shape.
     * @param fallbackTitle - Error title used when the server omits a problem title.
     * @returns The mapped success value, or an ErrorResponse on API/network failure.
     */
    private async handleResponse<TResponse, TResult>(
        call: Promise<AxiosResponse<TResponse>>,
        onSuccess: (data: TResponse) => TResult,
        fallbackTitle: string,
    ): Promise<TResult | ErrorResponse> {
        try {
            const { data } = await call;
            return onSuccess(data);
        } catch (error) {
            return this.toErrorResponse(error, fallbackTitle);
        }
    }

    /**
     * Converts an axios/network failure into the shared ErrorResponse contract.
     *
     * @param error - The thrown error, typically an AxiosError.
     * @param fallbackTitle - Title used when the server omits a problem title.
     * @returns A normalized ErrorResponse describing the failure.
     */
    private toErrorResponse(error: unknown, fallbackTitle: string): ErrorResponse {
        if (axios.isAxiosError(error) && error.response) {
            const problem = error.response.data as {
                title?: string;
                detail?: string;
                code?: string;
            };
            const problemCode = typeof problem?.code === "string" ? problem.code : undefined;
            return {
                success: false,
                code: error.response.status,
                title: problem?.title ?? fallbackTitle,
                message: problem?.detail || "The server could not process the request",
                kind: "error",
                problemCode,
            };
        }
        return {
            success: false,
            code: 0,
            title: fallbackTitle,
            message: "Network error — please try again",
            kind: "error",
        };
    }

    /**
     * Lists registered users, optionally filtered by role and status.
     *
     * @param accessToken - In-memory ADMIN access token.
     * @param params - Optional role, status, page, and size.
     * @returns A paged directory, or an ErrorResponse.
     */
    async listUsers(accessToken: string, params: AdminUserListParams = {}): Promise<AdminUserListResult> {
        return this.handleResponse(
            httpClient.get<AdminUserListResponse>("/admin/users", {
                ...bearer(accessToken),
                params: toQueryParams(params),
            }),
            (raw) => ({
                items: (raw.items ?? []).map(normalizeSummary),
                page: Number(raw.page),
                size: Number(raw.size),
                totalItems: Number(raw.totalItems),
                totalPages: Number(raw.totalPages),
            }),
            "Could not load users",
        );
    }

    /**
     * Loads one account for support. Does not return decrypted profile PII.
     *
     * @param accessToken - In-memory ADMIN access token.
     * @param userId - Target account id.
     * @returns User detail, or an ErrorResponse.
     */
    async getUser(accessToken: string, userId: string): Promise<AdminUserResult> {
        return this.handleResponse(
            httpClient.get<AdminUserDetail>(`/admin/users/${userId}`, bearer(accessToken)),
            normalizeDetail,
            "Could not load user",
        );
    }

    /**
     * Assigns a role. Revokes the target's refresh tokens on the server.
     *
     * @param accessToken - In-memory ADMIN access token.
     * @param userId - Target account id.
     * @param body - New role (`ADMIN` or `USER`).
     * @returns Updated detail, or an ErrorResponse (`LAST_ADMIN_REMOVAL` on 409).
     */
    async patchUser(
        accessToken: string,
        userId: string,
        body: AdminUserPatchRequest,
    ): Promise<AdminUserResult> {
        return this.handleResponse(
            httpClient.patch<AdminUserDetail>(`/admin/users/${userId}`, body, bearer(accessToken)),
            normalizeDetail,
            "Could not update user role",
        );
    }
}

export const adminUserApi = new AdminUserApi();
