/**
 * Account security page.
 *
 * Shows whether the current user has two-factor authentication enabled and lets them start
 * enrollment or disable it. Disabling re-authenticates with a current authenticator code.
 */
import { useEffect, useState } from "react";
import * as React from "react";
import { useNavigate } from "react-router";
import { authApi } from "../auth/api.ts";
import { useAuth } from "../context/useAuth.ts";

type StatusStage = "loading" | "ready" | "unavailable";

function AccountSecurityPage() {
    const auth = useAuth();
    const navigate = useNavigate();
    const accessToken = auth.authenticatedSession?.accessToken ?? "";

    const [stage, setStage] = useState<StatusStage>("loading");
    const [enabled, setEnabled] = useState(false);
    const [disableCode, setDisableCode] = useState("");
    const [errorMessage, setErrorMessage] = useState("");
    const [statusMessage, setStatusMessage] = useState("");
    const [isSubmitting, setIsSubmitting] = useState(false);

    useEffect(() => {
        if (accessToken.length === 0) {
            return;
        }
        let active = true;
        async function loadStatus() {
            const result = await authApi.twoFactorStatus(accessToken);
            if (!active) {
                return;
            }
            if (result.kind === "error") {
                setStage("unavailable");
                setErrorMessage(result.message);
                return;
            }
            setEnabled(result.enabled);
            setStage("ready");
        }
        void loadStatus();
        return () => {
            active = false;
        };
    }, [accessToken]);

    async function handleDisable(event: React.SyntheticEvent<HTMLFormElement>) {
        event.preventDefault();
        if (disableCode.trim().length === 0) {
            setErrorMessage("Enter a current authenticator code to disable two-factor authentication.");
            return;
        }
        setIsSubmitting(true);
        const result = await authApi.disableTotp(accessToken, disableCode.trim());
        setIsSubmitting(false);
        if ("kind" in result && result.kind === "error") {
            setErrorMessage("That code was not accepted. Please try again.");
            setDisableCode("");
            return;
        }
        setEnabled(false);
        setDisableCode("");
        setErrorMessage("");
        setStatusMessage("Two-factor authentication has been disabled.");
    }

    return (
        <div className="flex min-h-screen flex-col items-center justify-center bg-[#fffaf0] px-4 py-12 text-stone-900 sm:px-6 lg:px-8">
            <div className="w-full max-w-md rounded-md border border-amber-100 bg-white p-8 shadow-sm">
                <h1 className="text-2xl font-semibold text-stone-950">Account security</h1>

                {stage === "loading" && (
                    <p className="mt-4 text-sm text-stone-600">Loading your security settings...</p>
                )}

                {stage === "unavailable" && (
                    <p className="mt-4 text-sm text-red-500">{errorMessage}</p>
                )}

                {stage === "ready" && (
                    <div className="mt-4 space-y-5">
                        <div className="rounded-md bg-amber-50 px-4 py-3 text-sm text-stone-800">
                            Two-factor authentication is{" "}
                            <span className="font-semibold">{enabled ? "enabled" : "disabled"}</span>.
                        </div>

                        {!enabled && (
                            <button
                                type="button"
                                onClick={() => navigate("/2fa/setup")}
                                className="w-full rounded-md bg-stone-900 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-stone-700"
                            >
                                Enable two-factor authentication
                            </button>
                        )}

                        {enabled && (
                            <form onSubmit={handleDisable} className="space-y-4">
                                <label htmlFor="disableCode" className="block text-sm font-semibold text-stone-800">
                                    Enter a current code to disable
                                </label>
                                <input
                                    id="disableCode"
                                    value={disableCode}
                                    onChange={(event) => setDisableCode(event.target.value)}
                                    type="text"
                                    inputMode="numeric"
                                    autoComplete="one-time-code"
                                    required
                                    className="block w-full rounded-md border border-amber-200 bg-[#fffdf7] px-3 py-2 text-sm text-stone-900 shadow-sm outline-none focus:border-amber-500 focus:ring-2 focus:ring-amber-500/20"
                                />
                                <button
                                    type="submit"
                                    disabled={isSubmitting}
                                    className="w-full rounded-md border border-red-200 bg-white px-4 py-2.5 text-sm font-semibold text-red-600 transition hover:bg-red-50 disabled:opacity-60"
                                >
                                    {isSubmitting ? "Disabling..." : "Disable two-factor authentication"}
                                </button>
                            </form>
                        )}

                        <div className="text-center text-sm font-medium text-green-600">{statusMessage}</div>
                        <div className="text-center text-sm font-medium text-red-500">{errorMessage}</div>
                    </div>
                )}
            </div>
        </div>
    );
}

export default AccountSecurityPage;
