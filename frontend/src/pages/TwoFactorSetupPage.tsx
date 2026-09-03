/**
 * TOTP enrollment page.
 *
 * Starts enrollment to obtain a shared secret and otpauth URI, lets the user confirm a first
 * valid code, then displays the one-time recovery codes. The TOTP secret is shown only during
 * setup and is never persisted in the browser.
 */
import { useEffect, useMemo, useRef, useState } from "react";
import * as React from "react";
import { useNavigate } from "react-router";
import qrcode from "qrcode-generator";
import { authApi } from "../auth/api.ts";
import { useAuth } from "../context/useAuth.ts";
import NavBar from "../components/NavBar.tsx";
import Footer from "../components/Footer.tsx";
import PageMeta from "../seo/PageMeta.tsx";
import { ROUTE_META } from "../seo/routeMeta.ts";

type SetupStage = "loading" | "scan" | "done" | "unavailable";

const ADMIN_AUTHORITY = "ADMIN";

function TwoFactorSetupPage() {
    const auth = useAuth();
    const navigate = useNavigate();
    const accessToken = auth.authenticatedSession?.accessToken ?? "";
    const isAdmin = auth.authenticatedSession?.authority === ADMIN_AUTHORITY;

    const [stage, setStage] = useState<SetupStage>("loading");
    const [secret, setSecret] = useState("");
    const [otpauthUri, setOtpauthUri] = useState("");
    const [code, setCode] = useState("");
    const [recoveryCodes, setRecoveryCodes] = useState<readonly string[]>([]);
    const [errorMessage, setErrorMessage] = useState("");
    const [isSubmitting, setIsSubmitting] = useState(false);
    const started = useRef(false);

    useEffect(() => {
        if (started.current || accessToken.length === 0) {
            return;
        }
        started.current = true;
        async function startSetup() {
            const result = await authApi.setupTotp(accessToken);
            if (result.kind === "error") {
                setErrorMessage(result.message);
                setStage("unavailable");
                return;
            }
            setSecret(result.secret);
            setOtpauthUri(result.otpauthUri);
            setStage("scan");
        }
        void startSetup();
    }, [accessToken]);

    const qrCodeDataUrl = useMemo(() => {
        if (otpauthUri.length === 0) {
            return "";
        }
        const qr = qrcode(0, "M");
        qr.addData(otpauthUri);
        qr.make();
        return qr.createDataURL(6, 8);
    }, [otpauthUri]);

    async function handleConfirm(event: React.SyntheticEvent<HTMLFormElement>) {
        event.preventDefault();
        if (code.trim().length === 0) {
            setErrorMessage("Enter the 6-digit code from your authenticator app.");
            return;
        }
        setIsSubmitting(true);
        const result = await authApi.confirmTotp(accessToken, code.trim());
        setIsSubmitting(false);
        if (result.kind === "error") {
            setErrorMessage("That code was not accepted. Please try again.");
            setCode("");
            return;
        }
        if (auth.authenticatedSession) {
            auth.login({
                ...auth.authenticatedSession,
                adminTwoFactorEnrollmentRequired: false,
            });
        }
        setRecoveryCodes(result.recoveryCodes);
        setErrorMessage("");
        setStage("done");
    }

    return (
        <div className="min-h-screen bg-stone-50 text-stone-900">
            <PageMeta title={ROUTE_META.twoFactorSetup.title} description={ROUTE_META.twoFactorSetup.description} />
            <NavBar />
            <main className="mx-auto max-w-3xl px-4 py-10 sm:px-6 lg:px-8">
            <div className="w-full rounded-md border border-amber-100 bg-white p-8 shadow-sm">
                <h1 className="text-2xl font-semibold text-stone-950">Set up two-factor authentication</h1>

                {stage === "loading" && (
                    <p className="mt-4 text-sm text-stone-600">Preparing your setup...</p>
                )}

                {stage === "unavailable" && (
                    <div className="mt-4">
                        <p className="text-sm text-red-500">{errorMessage}</p>
                        <button
                            type="button"
                            onClick={() => navigate("/account/security")}
                            className="mt-6 w-full rounded-md border border-amber-200 bg-white px-4 py-2.5 text-sm font-semibold text-stone-800 transition hover:bg-amber-50"
                        >
                            Back to security settings
                        </button>
                    </div>
                )}

                {stage === "scan" && (
                    <form onSubmit={handleConfirm} className="mt-4 space-y-5">
                        <p className="text-sm text-stone-600">
                            Scan this QR code with your authenticator app (Google Authenticator, 1Password, etc.),
                            then enter the generated 6-digit code to finish.
                        </p>
                        {qrCodeDataUrl.length > 0 && (
                            <div className="flex justify-center">
                                <img
                                    src={qrCodeDataUrl}
                                    alt="QR code encoding the two-factor authenticator setup URI"
                                    className="h-48 w-48 rounded-md border border-amber-100 bg-white p-2"
                                />
                            </div>
                        )}
                        <div>
                            <span className="block text-xs font-semibold uppercase tracking-wide text-stone-500">
                                Can&apos;t scan? Enter this key manually
                            </span>
                            <code className="mt-1 block break-all rounded-md bg-amber-50 px-3 py-2 text-sm text-stone-900">{secret}</code>
                        </div>
                        <div>
                            <label htmlFor="code" className="block text-sm font-semibold text-stone-800">Authenticator code</label>
                            <input
                                id="code"
                                value={code}
                                onChange={(event) => setCode(event.target.value)}
                                type="text"
                                inputMode="numeric"
                                autoComplete="one-time-code"
                                required
                                className="mt-2 block w-full rounded-md border border-amber-200 bg-[#fffdf7] px-3 py-2 text-sm text-stone-900 shadow-sm outline-none focus:border-amber-500 focus:ring-2 focus:ring-amber-500/20"
                            />
                        </div>
                        <button
                            type="submit"
                            disabled={isSubmitting}
                            className="flex w-full justify-center rounded-md bg-stone-900 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-stone-700 disabled:opacity-60"
                        >
                            {isSubmitting ? "Confirming..." : "Confirm and enable"}
                        </button>
                        <div className="text-center text-sm font-medium text-red-500">{errorMessage}</div>
                    </form>
                )}

                {stage === "done" && (
                    <div className="mt-4 space-y-5">
                        <p className="text-sm text-stone-700">
                            Two-factor authentication is enabled. Save these recovery codes somewhere safe.
                            Each code can be used once and they are shown only now.
                        </p>
                        <ul className="grid grid-cols-2 gap-2 rounded-md bg-amber-50 p-4 font-mono text-sm text-stone-900">
                            {recoveryCodes.map((recoveryCode) => (
                                <li key={recoveryCode}>{recoveryCode}</li>
                            ))}
                        </ul>
                        {isAdmin && (
                            <button
                                type="button"
                                onClick={() => navigate("/admin")}
                                className="w-full rounded-md bg-stone-900 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-stone-700"
                            >
                                Continue to admin
                            </button>
                        )}
                        <button
                            type="button"
                            onClick={() => navigate("/account/security")}
                            className={`w-full rounded-md px-4 py-2.5 text-sm font-semibold transition ${
                                isAdmin
                                    ? "border border-amber-200 bg-white text-stone-800 hover:bg-amber-50"
                                    : "bg-stone-900 text-white hover:bg-stone-700"
                            }`}
                        >
                            I have saved my recovery codes
                        </button>
                    </div>
                )}
            </div>
            </main>
            <Footer />
        </div>
    );
}

export default TwoFactorSetupPage;
