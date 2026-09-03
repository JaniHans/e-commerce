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
import NavBar from "../components/NavBar.tsx";
import Footer from "../components/Footer.tsx";
import PageMeta from "../seo/PageMeta.tsx";
import { ROUTE_META } from "../seo/routeMeta.ts";

type StatusStage = "loading" | "ready" | "unavailable";

const ADMIN_AUTHORITY = "ADMIN";

function AccountSecurityPage() {
    const auth = useAuth();
    const navigate = useNavigate();
    const accessToken = auth.authenticatedSession?.accessToken ?? "";
    const isAdmin = auth.authenticatedSession?.authority === ADMIN_AUTHORITY;

    const [stage, setStage] = useState<StatusStage>("loading");
    const [enabled, setEnabled] = useState(false);
    const [disableCode, setDisableCode] = useState("");
    const [errorMessage, setErrorMessage] = useState("");
    const [statusMessage, setStatusMessage] = useState("");
    const [isSubmitting, setIsSubmitting] = useState(false);
    const [showRegenerateForm, setShowRegenerateForm] = useState(false);
    const [regenerateCode, setRegenerateCode] = useState("");
    const [regeneratedCodes, setRegeneratedCodes] = useState<readonly string[]>([]);
    const [isRegenerating, setIsRegenerating] = useState(false);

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

    async function handleRegenerate(event: React.SyntheticEvent<HTMLFormElement>) {
        event.preventDefault();
        if (regenerateCode.trim().length === 0) {
            setErrorMessage("Enter a current authenticator code to regenerate recovery codes.");
            return;
        }
        setIsRegenerating(true);
        const result = await authApi.regenerateRecoveryCodes(accessToken, regenerateCode.trim());
        setIsRegenerating(false);
        if (result.kind === "error") {
            setErrorMessage("That code was not accepted. Please try again.");
            setRegenerateCode("");
            return;
        }
        setRegeneratedCodes(result.recoveryCodes);
        setRegenerateCode("");
        setErrorMessage("");
        setStatusMessage("");
        setShowRegenerateForm(false);
    }

    return (
        <div className="min-h-screen bg-stone-50 text-stone-900">
            <PageMeta title={ROUTE_META.accountSecurity.title} description={ROUTE_META.accountSecurity.description} />
            <NavBar />
            <main className="mx-auto max-w-3xl px-4 py-10 sm:px-6 lg:px-8">
            <div className="w-full rounded-md border border-amber-100 bg-white p-8 shadow-sm">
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

                        {enabled && isAdmin && (
                            <p className="rounded-md border border-amber-200 bg-white px-4 py-3 text-sm text-stone-700">
                                Admin accounts cannot disable two-factor authentication. You can still
                                regenerate recovery codes below.
                            </p>
                        )}

                        {!enabled && (
                            <>
                                {isAdmin && (
                                    <p className="rounded-md border border-amber-200 bg-white px-4 py-3 text-sm text-stone-700">
                                        Admin accounts must enable two-factor authentication before using the
                                        console. Set it up below, then continue to admin.
                                    </p>
                                )}
                                <button
                                    type="button"
                                    onClick={() => navigate("/2fa/setup")}
                                    className="w-full rounded-md bg-stone-900 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-stone-700"
                                >
                                    Enable two-factor authentication
                                </button>
                            </>
                        )}

                        {enabled && regeneratedCodes.length > 0 && (
                            <div className="space-y-3 rounded-md bg-amber-50 p-4">
                                <p className="text-sm text-stone-700">
                                    Save these new recovery codes somewhere safe. Your old codes no longer work,
                                    and each of these can be used once. They are shown only now.
                                </p>
                                <ul className="grid grid-cols-2 gap-2 font-mono text-sm text-stone-900">
                                    {regeneratedCodes.map((recoveryCode) => (
                                        <li key={recoveryCode}>{recoveryCode}</li>
                                    ))}
                                </ul>
                                <button
                                    type="button"
                                    onClick={() => setRegeneratedCodes([])}
                                    className="w-full rounded-md bg-stone-900 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-stone-700"
                                >
                                    I have saved my recovery codes
                                </button>
                            </div>
                        )}

                        {enabled && regeneratedCodes.length === 0 && !showRegenerateForm && (
                            <button
                                type="button"
                                onClick={() => setShowRegenerateForm(true)}
                                className="w-full rounded-md border border-amber-200 bg-white px-4 py-2.5 text-sm font-semibold text-stone-800 transition hover:bg-amber-50"
                            >
                                Regenerate recovery codes
                            </button>
                        )}

                        {enabled && regeneratedCodes.length === 0 && showRegenerateForm && (
                            <form onSubmit={handleRegenerate} className="space-y-4">
                                <label htmlFor="regenerateCode" className="block text-sm font-semibold text-stone-800">
                                    Enter a current code to regenerate recovery codes
                                </label>
                                <input
                                    id="regenerateCode"
                                    value={regenerateCode}
                                    onChange={(event) => setRegenerateCode(event.target.value)}
                                    type="text"
                                    inputMode="numeric"
                                    autoComplete="one-time-code"
                                    required
                                    className="block w-full rounded-md border border-amber-200 bg-[#fffdf7] px-3 py-2 text-sm text-stone-900 shadow-sm outline-none focus:border-amber-500 focus:ring-2 focus:ring-amber-500/20"
                                />
                                <div className="flex gap-3">
                                    <button
                                        type="submit"
                                        disabled={isRegenerating}
                                        className="flex-1 rounded-md bg-stone-900 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-stone-700 disabled:opacity-60"
                                    >
                                        {isRegenerating ? "Regenerating..." : "Regenerate"}
                                    </button>
                                    <button
                                        type="button"
                                        onClick={() => {
                                            setShowRegenerateForm(false);
                                            setRegenerateCode("");
                                        }}
                                        className="flex-1 rounded-md border border-amber-200 bg-white px-4 py-2.5 text-sm font-semibold text-stone-800 transition hover:bg-amber-50"
                                    >
                                        Cancel
                                    </button>
                                </div>
                            </form>
                        )}

                        {enabled && !isAdmin && (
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
            </main>
            <Footer />
        </div>
    );
}

export default AccountSecurityPage;
