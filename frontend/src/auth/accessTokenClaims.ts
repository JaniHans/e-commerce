/**
 * Reads identity claims from an app JWT access token payload.
 *
 * Used after `/auth/refresh`, which returns tokens only. The backend already
 * embeds `sub` (user id) and `Role` in the access token, so the UI can restore
 * PrivateRoute checks without enlarging the refresh response DTO.
 */

export type AccessTokenClaims = {
    /** User id from the JWT `sub` claim. */
    id: string;
    /** App role from the JWT `Role` claim, when present. */
    authority?: string;
};

/**
 * Decodes the JWT payload (no signature verification) and extracts session ids.
 *
 * @param accessToken - Bearer access token returned by login or refresh.
 * @returns User id and optional authority, or `null` when the token is malformed.
 */
export function readAccessTokenClaims(accessToken: string): AccessTokenClaims | null {
    const parts = accessToken.split(".");
    if (parts.length < 2) {
        return null;
    }

    try {
        const payloadJson = base64UrlDecode(parts[1]);
        const payload = JSON.parse(payloadJson) as { sub?: unknown; Role?: unknown };
        if (typeof payload.sub !== "string" || payload.sub.length === 0) {
            return null;
        }

        return {
            id: payload.sub,
            authority: typeof payload.Role === "string" ? payload.Role : undefined,
        };
    } catch {
        return null;
    }
}

/**
 * Decodes a base64url JWT segment into a UTF-8 string.
 *
 * @param value - The encoded JWT payload segment.
 * @returns The decoded string.
 */
function base64UrlDecode(value: string): string {
    const normalized = value.replace(/-/g, "+").replace(/_/g, "/");
    const padded = normalized.padEnd(Math.ceil(normalized.length / 4) * 4, "=");
    return atob(padded);
}
