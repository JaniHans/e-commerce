/**
 * Registers the session refresh callback used by the shared HTTP client on 401.
 *
 * AuthProvider supplies the implementation so a rotated access token is written
 * back into in-memory session state.
 */
type RefreshAccessToken = () => Promise<string | null>;

let refreshAccessToken: RefreshAccessToken | null = null;

/**
 * Stores the refresh callback. Pass {@code null} to unregister (unmount).
 *
 * @param handler - Returns a new access token, or {@code null} when refresh fails.
 */
export function registerAccessTokenRefresh(handler: RefreshAccessToken | null): void {
    refreshAccessToken = handler;
}

/**
 * @returns The current refresh callback, or {@code null} when none is registered.
 */
export function getAccessTokenRefresh(): RefreshAccessToken | null {
    return refreshAccessToken;
}
