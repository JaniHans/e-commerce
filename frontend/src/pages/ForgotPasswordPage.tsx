import { useState, type FormEvent } from "react";
import { Link } from "react-router";
import { authApi } from "../auth/api.ts";
import type { ForgotPasswordRequest, PasswordRecoveryResult } from "../auth/types.ts";
import { captchaProvider } from "../security/captcha/provider.ts";
import PageMeta from "../seo/PageMeta.tsx";
import { ROUTE_META } from "../seo/routeMeta.ts";

function ForgotPasswordPage() {
    const [email, setEmail] = useState("");
    const [message, setMessage] = useState("");
    const [errorMessage, setErrorMessage] = useState("");
    const [isLoading, setIsLoading] = useState(false);

    async function handleSubmit(event: FormEvent<HTMLFormElement>) {
        event.preventDefault();
        setErrorMessage("");
        setMessage("");

        if (!validateEmail(email)) {
            return;
        }

        setIsLoading(true);
        let captchaToken: string | undefined;
        try {
            captchaToken = await captchaProvider.execute("forgot_password");
        } catch {
            setIsLoading(false);
            setErrorMessage("CAPTCHA verification could not be started. Try again.");
            return;
        }
        const request: ForgotPasswordRequest = { email, captchaToken };
        const result: PasswordRecoveryResult = await authApi.requestPasswordReset(request);
        setIsLoading(false);

        if (result.kind === "error") {
            setErrorMessage(`${result.code} ${result.title}: ${result.message}`);
            return;
        }

        setMessage(result.message);
    }

    function validateEmail(input: string): boolean {
        if (input.trim().length < 7 || input.trim().length > 64) {
            setErrorMessage("Enter a valid email address before requesting a reset link.");
            return false;
        }
        return true;
    }

    return (
        <main className="flex min-h-screen items-center justify-center bg-[#fffaf0] px-4 py-12 text-stone-900">
            <PageMeta title={ROUTE_META.forgotPassword.title} description={ROUTE_META.forgotPassword.description} />
            <section className="w-full max-w-md rounded-md border border-amber-100 bg-white p-8 shadow-sm">
                <div className="mb-8 text-center">
                    <p className="text-sm font-semibold tracking-[0.28em] text-amber-700">ACCOUNT RECOVERY</p>
                    <h1 className="mt-3 text-3xl font-semibold text-stone-950">Reset your password</h1>
                    <p className="mt-3 text-sm leading-6 text-stone-600">
                        Enter your account email. If it can be recovered, a reset link will be sent.
                    </p>
                </div>

                <form onSubmit={handleSubmit} className="space-y-6">
                    <div>
                        <label htmlFor="email" className="block text-sm font-semibold text-stone-800">
                            Email address
                        </label>
                        <input
                            id="email"
                            value={email}
                            onChange={(event) => setEmail(event.target.value)}
                            name="email"
                            type="email"
                            required
                            autoComplete="email"
                            className="mt-2 block w-full rounded-md border border-amber-200 bg-[#fffdf7] px-3 py-2 text-sm text-stone-900 shadow-sm outline-none placeholder:text-stone-400 focus:border-amber-500 focus:ring-2 focus:ring-amber-500/20"
                        />
                    </div>

                    <button
                        type="submit"
                        disabled={isLoading}
                        className="flex w-full justify-center rounded-md bg-stone-900 px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700 disabled:cursor-not-allowed disabled:bg-stone-400"
                    >
                        {isLoading ? "Sending..." : "Send reset link"}
                    </button>
                </form>

                <div className="mt-4 text-center text-sm font-medium text-green-600">{message}</div>
                <div className="mt-4 text-center text-sm font-medium text-red-500">{errorMessage}</div>

                <p className="mt-6 text-center text-sm text-stone-600">
                    Remembered your password?{" "}
                    <Link to="/login" className="font-semibold text-amber-700 hover:text-amber-800">
                        Log in
                    </Link>
                </p>
            </section>
        </main>
    );
}

export default ForgotPasswordPage;
