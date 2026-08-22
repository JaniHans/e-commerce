/**
 * Authenticated profile API client (JWT required).
 *
 * Matches GET /api/profile and PUT /api/profile.
 */
import axios, { type AxiosResponse } from "axios";
import { httpClient } from "../axios/httpClient.ts";
import type { ErrorResponse } from "../auth/types.ts";
import type { ShippingAddress } from "../checkout/types.ts";
import type { Profile, ProfileResult, ProfileUpdateRequest } from "./types.ts";

function bearer(accessToken: string): { headers: { Authorization: string } } {
    return { headers: { Authorization: `Bearer ${accessToken}` } };
}

function normalizeAddress(raw: ShippingAddress | null | undefined): ShippingAddress {
    return {
        street: raw?.street ?? "",
        city: raw?.city ?? "",
        state: raw?.state ?? "",
        postalCode: raw?.postalCode ?? "",
        country: raw?.country ?? "",
    };
}

function normalizeProfile(raw: Profile): Profile {
    return {
        email: raw.email ?? "",
        firstName: raw.firstName ?? "",
        lastName: raw.lastName ?? "",
        phone: raw.phone ?? "",
        address: normalizeAddress(raw.address),
        passwordChanged: Boolean(raw.passwordChanged),
    };
}

class ProfileApi {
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

    private toErrorResponse(error: unknown, fallbackTitle: string): ErrorResponse {
        if (axios.isAxiosError(error) && error.response) {
            const problem = error.response.data as {
                title?: string;
                detail?: string;
                errors?: Record<string, string>;
                code?: string;
            };
            const fieldMessages = problem?.errors ? Object.values(problem.errors).join(" ") : "";
            const problemCode = typeof problem?.code === "string" ? problem.code : undefined;
            return {
                success: false,
                code: error.response.status,
                title: problem?.title ?? fallbackTitle,
                message: fieldMessages || problem?.detail || "The server could not process the request",
                kind: "error",
                errors: problem?.errors,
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
     * Loads the authenticated user's profile. Missing name/address rows are empty strings.
     *
     * @param accessToken - Bearer JWT
     * @returns Profile fields, or an {@link ErrorResponse}
     */
    async getProfile(accessToken: string): Promise<ProfileResult> {
        return this.handleResponse(
            httpClient.get<Profile>("/profile", bearer(accessToken)),
            normalizeProfile,
            "Could not load profile",
        );
    }

    /**
     * Replaces email, name, phone, saved address, and optionally the password.
     *
     * @param accessToken - Bearer JWT
     * @param body - Validated replacement payload
     * @returns Updated profile (`passwordChanged` when refresh tokens were revoked), or an error
     */
    async updateProfile(accessToken: string, body: ProfileUpdateRequest): Promise<ProfileResult> {
        return this.handleResponse(
            httpClient.put<Profile>("/profile", body, bearer(accessToken)),
            normalizeProfile,
            "Could not update profile",
        );
    }
}

export const profileApi = new ProfileApi();
