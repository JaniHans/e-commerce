/**
 * In-memory authentication state for the storefront SPA.
 *
 * On mount, when a prior login left a {@link hasSessionHint} flag, restores the
 * session via `/auth/refresh` (HttpOnly cookie). Guests and anonymous visitors
 * skip that call entirely.
 */
import { type ReactNode, useEffect, useRef, useState } from "react";
import { authApi } from "../auth/api.ts";
import { registerAccessTokenRefresh } from "../auth/accessTokenRefresh.ts";
import { readAccessTokenClaims } from "../auth/accessTokenClaims.ts";
import { greetingFirstName } from "../auth/greetingName.ts";
import {
    clearSessionHint,
    hasSessionHint,
    setSessionHint,
} from "../auth/sessionHint.ts";
import type { LoginResponse } from "../auth/types.ts";
import { AuthContext } from "./AuthContext.ts";

interface AuthContextProps {
    children: ReactNode;
}

/**
 * Builds a {@link LoginResponse} from a refresh (or OAuth) access-token payload.
 *
 * @param accessToken - New bearer access token.
 * @param tokenType - Token type from the auth response.
 * @param expiresIn - Access-token lifetime in seconds.
 * @param message - Human-readable status message.
 * @param firstName - Profile first name from the auth response, when present.
 * @returns A session object suitable for {@link AuthContextType.login}, or `null`
 *          when the token payload cannot be read.
 */
function sessionFromAccessToken(
    accessToken: string,
    tokenType: string,
    expiresIn: number,
    message: string,
    firstName?: string | null,
): LoginResponse | null {
    const claims = readAccessTokenClaims(accessToken);
    if (!claims) {
        return null;
    }

    return {
        id: claims.id,
        accessToken,
        tokenType,
        expiresIn,
        authority: claims.authority,
        success: true,
        message,
        kind: "login",
        displayName: greetingFirstName(firstName),
    };
}

function AuthProvider({ children }: AuthContextProps) {
    const [authenticatedSession, setAuthenticatedSession] = useState<LoginResponse | null>(null);
    const [isGuest, setIsGuest] = useState<boolean>(false);
    const [authReady, setAuthReady] = useState<boolean>(false);
    const bootstrapStarted = useRef(false);

    const login = (loggedInUser: LoginResponse) => {
        setSessionHint();
        setIsGuest(false);
        setAuthenticatedSession(loggedInUser);
    };

    const logout = () => {
        clearSessionHint();
        setIsGuest(false);
        setAuthenticatedSession(null);
    };

    const continueAsGuest = () => {
        clearSessionHint();
        setAuthenticatedSession(null);
        setIsGuest(true);
    };

    useEffect(() => {
        // Refresh rotates the cookie; StrictMode must not run rotation twice.
        if (bootstrapStarted.current) {
            return;
        }
        bootstrapStarted.current = true;

        async function restoreSession(): Promise<void> {
            if (!hasSessionHint()) {
                setAuthReady(true);
                return;
            }

            try {
                const response = await authApi.refresh();
                if (!response.accessToken) {
                    throw new Error("Refresh response did not include an access token");
                }

                const session = sessionFromAccessToken(
                    response.accessToken,
                    response.tokenType,
                    response.expiresIn,
                    response.message,
                    response.firstName,
                );
                if (!session) {
                    throw new Error("Access token claims could not be read");
                }

                setSessionHint();
                setIsGuest(false);
                setAuthenticatedSession(session);
            } catch {
                clearSessionHint();
                setAuthenticatedSession(null);
            } finally {
                setAuthReady(true);
            }
        }

        void restoreSession();
    }, []);

    useEffect(() => {
        registerAccessTokenRefresh(async () => {
            try {
                const response = await authApi.refresh();
                if (!response.accessToken) {
                    throw new Error("Refresh response did not include an access token");
                }
                const session = sessionFromAccessToken(
                    response.accessToken,
                    response.tokenType,
                    response.expiresIn,
                    response.message,
                    response.firstName,
                );
                if (!session) {
                    throw new Error("Access token claims could not be read");
                }
                setSessionHint();
                setIsGuest(false);
                setAuthenticatedSession((previous) => ({
                    ...session,
                    displayName: session.displayName ?? greetingFirstName(previous?.displayName),
                    adminTwoFactorEnrollmentRequired: previous?.adminTwoFactorEnrollmentRequired,
                }));
                return session.accessToken;
            } catch {
                clearSessionHint();
                setAuthenticatedSession(null);
                return null;
            }
        });
        return () => {
            registerAccessTokenRefresh(null);
        };
    }, []);

    if (!authReady) {
        return (
            <div className="flex min-h-screen items-center justify-center bg-[#fffaf0] text-stone-700">
                <p className="text-sm font-medium tracking-wide">Loading…</p>
            </div>
        );
    }

    return (
        <AuthContext value={{ authenticatedSession, isGuest, login, logout, continueAsGuest }}>
            {children}
        </AuthContext>
    );
}

export default AuthProvider;
