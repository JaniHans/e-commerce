import {useEffect, useRef, useState} from "react";
import {useNavigate, useSearchParams} from "react-router";
import {readAccessTokenClaims} from "../auth/accessTokenClaims.ts";
import {authApi} from "../auth/api.ts";
import type {LoginResponse} from "../auth/types.ts";
import {useAuth} from "../context/useAuth.ts";

/**
 * Picks a short greeting label from OAuth handoff query params.
 * Preference: OIDC given_name → app username → email.
 */
function resolveOAuthDisplayName(
    firstName: string | null,
    username: string | null,
    email: string | null,
): string | undefined {
    const trimmedFirstName = firstName?.trim();
    if (trimmedFirstName) {
        return trimmedFirstName;
    }
    const trimmedUsername = username?.trim();
    if (trimmedUsername) {
        return trimmedUsername;
    }
    const trimmedEmail = email?.trim();
    return trimmedEmail || undefined;
}

function OAuthCallbackPage() {
    const [message, setMessage] = useState("Completing Google sign-in...");
    // useRef persists across renders without causing re-renders; it guards the one-time refresh call.
    const started = useRef(false);
    // Auth context stores the same LoginResponse session shape used by normal password login.
    const auth = useAuth();
    // Imperative redirect after OAuth is converted into the app's normal session model.
    const navigate = useNavigate();
    const [searchParams] = useSearchParams();

    useEffect(() => {
        // Runs after Google redirects back to React; backend cookies are already set at this point.
        async function completeOAuthLogin() {
            // React development rendering can re-run effects; refresh-token rotation must happen only once.
            if (started.current) {
                return;
            }
            started.current = true;

            try {
                // Backend OAuth success already set the HttpOnly refresh cookie, so refresh restores app session.
                const response = await authApi.refresh();

                if (!response.accessToken) {
                    throw new Error("Refresh response did not include an access token");
                }

                const claims = readAccessTokenClaims(response.accessToken);
                if (!claims) {
                    throw new Error("Access token claims could not be read");
                }

                const displayName = resolveOAuthDisplayName(
                    searchParams.get("firstName"),
                    searchParams.get("username"),
                    searchParams.get("email"),
                );

                // Keep the same in-memory session shape PrivateRoute expects after password login.
                const adminEnrolmentRequired = searchParams.get("admin2fa") === "required";
                const session: LoginResponse = {
                    id: claims.id,
                    accessToken: response.accessToken,
                    tokenType: response.tokenType,
                    expiresIn: response.expiresIn,
                    authority: claims.authority,
                    success: true,
                    message: response.message,
                    kind: "login",
                    displayName,
                    adminTwoFactorEnrollmentRequired: adminEnrolmentRequired,
                };

                auth.login(session);
                navigate(adminEnrolmentRequired ? "/account/security" : "/");
            } catch {
                setMessage("Google sign-in failed. Redirecting to login...");
                setTimeout(() => navigate("/login?oauth=failed"), 1200);
            }
        }

        completeOAuthLogin()
    }, [auth, navigate, searchParams]);

    return (
        <div className="flex min-h-screen items-center justify-center bg-[#fffaf0] px-6 text-stone-900">
            <div className="rounded-md border border-amber-100 bg-white px-8 py-6 text-center shadow-sm">
                <p className="text-sm font-semibold tracking-[0.18em] text-amber-700">GOOGLE LOGIN</p>
                <h1 className="mt-3 text-2xl font-semibold">{message}</h1>
            </div>
        </div>
    );
}

export default OAuthCallbackPage;
