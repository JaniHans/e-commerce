/**
 * Second-factor verification page.
 *
 * Handles both the password-login flow (challenge passed via router state) and the Google
 * OAuth flow (challenge passed as a `?challenge=` query parameter). It submits the challenge
 * plus a TOTP or recovery code and only populates the auth context once a full session is
 * returned. Failures keep the user on the page with a generic message.
 */
import { useState } from "react";
import * as React from "react";
import { useLocation, useNavigate, useSearchParams } from "react-router";
import { authApi } from "../auth/api.ts";
import { useAuth } from "../context/useAuth.ts";
import PageMeta from "../seo/PageMeta.tsx";
import { ROUTE_META } from "../seo/routeMeta.ts";

const ADMIN_AUTHORITY = "ADMIN";

interface ChallengeLocationState {
    challengeId?: string;
    expiresIn?: number;
}

function TwoFactorVerifyPage() {
    const location = useLocation();
    const [searchParams] = useSearchParams();
    const navigate = useNavigate();
    const auth = useAuth();

    const stateChallenge = (location.state as ChallengeLocationState | null)?.challengeId;
    const challengeId = stateChallenge ?? searchParams.get("challenge") ?? "";

    const [code, setCode] = useState("");
    const [errorMessage, setErrorMessage] = useState("");
    const [isLoading, setIsLoading] = useState(false);

    async function handleSubmit(event: React.SyntheticEvent<HTMLFormElement>) {
        event.preventDefault();
        if (!challengeId) {
            setErrorMessage("Your verification session has expired. Please log in again.");
            return;
        }
        if (code.trim().length === 0) {
            setErrorMessage("Enter the code from your authenticator app or a recovery code.");
            return;
        }
        setIsLoading(true);
        const result = await authApi.verifyTwoFactor({ challengeId, code: code.trim() });
        if (result.kind === "error") {
            setIsLoading(false);
            setErrorMessage("Invalid or expired code. Please try again.");
            setCode("");
            return;
        }
        auth.login({ ...result });
        setIsLoading(false);
        const destination = result.authority === ADMIN_AUTHORITY ? "/admin" : "/";
        navigate(destination);
    }

    if (!challengeId) {
        return (
            <main className="flex min-h-screen flex-col items-center justify-center bg-[#fffaf0] px-4 text-stone-900">
                <PageMeta title={ROUTE_META.twoFactorVerify.title} description={ROUTE_META.twoFactorVerify.description} />
                <div className="w-full max-w-md rounded-md border border-amber-100 bg-white p-8 text-center shadow-sm">
                    <h1 className="text-2xl font-semibold">Verification session expired</h1>
                    <p className="mt-3 text-sm text-stone-600">Please return to the login page and sign in again.</p>
                    <button
                        type="button"
                        onClick={() => navigate("/login")}
                        className="mt-6 w-full rounded-md bg-stone-900 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-stone-700"
                    >
                        Back to login
                    </button>
                </div>
            </main>
        );
    }

    return (
        <main className="flex min-h-screen flex-col items-center justify-center bg-[#fffaf0] px-4 py-12 text-stone-900 sm:px-6 lg:px-8">
            <PageMeta title={ROUTE_META.twoFactorVerify.title} description={ROUTE_META.twoFactorVerify.description} />
            <div className="mb-8 text-center">
                <h1 className="text-3xl font-semibold text-stone-950">Two-step verification</h1>
                <p className="mt-2 text-sm text-stone-600">
                    Enter the 6-digit code from your authenticator app, or a recovery code.
                </p>
            </div>
            <div className="w-full max-w-md rounded-md border border-amber-100 bg-white p-8 shadow-sm">
                <form onSubmit={handleSubmit} className="space-y-6">
                    <div>
                        <label htmlFor="code" className="block text-sm font-semibold text-stone-800">
                            Verification code
                        </label>
                        <div className="mt-2">
                            <input
                                id="code"
                                value={code}
                                onChange={(event) => setCode(event.target.value)}
                                name="code"
                                type="text"
                                inputMode="text"
                                autoComplete="one-time-code"
                                autoFocus
                                required
                                className="block w-full rounded-md border border-amber-200 bg-[#fffdf7] px-3 py-2 text-sm text-stone-900 shadow-sm outline-none placeholder:text-stone-400 focus:border-amber-500 focus:ring-2 focus:ring-amber-500/20"
                            />
                        </div>
                    </div>
                    <button
                        type="submit"
                        disabled={isLoading}
                        className="flex w-full justify-center rounded-md bg-stone-900 px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700 focus:outline-none focus:ring-2 focus:ring-amber-500 focus:ring-offset-2 disabled:opacity-60"
                    >
                        {isLoading ? "Verifying..." : "Verify"}
                    </button>
                    <div className="text-center text-sm font-medium text-red-500">{errorMessage}</div>
                </form>
            </div>
        </main>
    );
}

export default TwoFactorVerifyPage;
