/**
 * Client-side hint that an authenticated session was established.
 *
 * The HttpOnly refresh cookie cannot be read from JavaScript, so this
 * localStorage flag decides whether bootstrap should attempt `/auth/refresh`.
 * Guests and anonymous visitors never set the flag, so no API call is made.
 */

const HAS_SESSION_KEY = "hasSession";

/**
 * Returns whether a previous successful login left a session hint.
 *
 * @returns `true` when bootstrap should call `/auth/refresh`.
 */
export function hasSessionHint(): boolean {
    try {
        return localStorage.getItem(HAS_SESSION_KEY) === "1";
    } catch {
        return false;
    }
}

/**
 * Records that an authenticated session exists (refresh cookie expected).
 */
export function setSessionHint(): void {
    try {
        localStorage.setItem(HAS_SESSION_KEY, "1");
    } catch {
        // Ignore quota / private-mode failures; bootstrap simply skips refresh.
    }
}

/**
 * Clears the session hint after logout, guest browse, or a failed refresh.
 */
export function clearSessionHint(): void {
    try {
        localStorage.removeItem(HAS_SESSION_KEY);
    } catch {
        // Ignore storage failures.
    }
}
