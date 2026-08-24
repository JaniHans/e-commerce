/**
 * Authenticated profile API types aligned with GET/PUT /api/profile.
 */
import type { ErrorResponse } from "../auth/types.ts";
import type { ShippingAddress } from "../checkout/types.ts";

export type { ShippingAddress } from "../checkout/types.ts";

/** Checkout default ISO 3166-1 alpha-2 countries (EE, FI, LV, LT, DE). */
export const PROFILE_COUNTRIES = ["EE", "FI", "LV", "LT", "DE"] as const;

export type ProfileCountry = (typeof PROFILE_COUNTRIES)[number];

/**
 * Current account profile as returned by GET/PUT /profile.
 *
 * Empty strings mean the shopper has not filled that field yet. Password
 * material is never included. {@link Profile.passwordChanged} is true only on
 * PUT when the password hash was rotated and refresh tokens were revoked.
 */
export type Profile = {
    email: string;
    firstName: string;
    lastName: string;
    phone: string;
    address: ShippingAddress;
    passwordChanged: boolean;
};

/**
 * Authenticated replacement of the current user's account profile.
 *
 * {@link ProfileUpdateRequest.currentPassword} and {@link ProfileUpdateRequest.newPassword}
 * are omitted when the caller is only filling name and address. Email or
 * password changes require the current password.
 */
export type ProfileUpdateRequest = {
    email: string;
    firstName: string;
    lastName: string;
    phone: string;
    address: ShippingAddress;
    currentPassword?: string;
    newPassword?: string;
};

export type ProfileResult = Profile | ErrorResponse;

/**
 * Type guard for profile API error results.
 *
 * @param result - GET or PUT /profile outcome
 * @returns true when the result is an {@link ErrorResponse}
 */
export function isProfileError(result: ProfileResult): result is ErrorResponse {
    return (
        typeof result === "object" &&
        result !== null &&
        "kind" in result &&
        (result as { kind?: string }).kind === "error"
    );
}
