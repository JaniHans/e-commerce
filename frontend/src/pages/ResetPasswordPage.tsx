import { useState, type FormEvent } from "react";
import { Link, useNavigate, useSearchParams } from "react-router";
import { authApi } from "../auth/api.ts";
import type { PasswordRecoveryResult, ResetPasswordRequest } from "../auth/types.ts";
import PageMeta from "../seo/PageMeta.tsx";
import { ROUTE_META } from "../seo/routeMeta.ts";

function ResetPasswordPage() {
    // Reads the one-time reset token from /reset-password?token=... without storing it in component state.
    const [searchParams] = useSearchParams();
    // React Router imperative redirect used after a successful password reset.
    const navigate = useNavigate();
    // Missing tokens disable submit and show an immediate page-level error.
    const token = searchParams.get("token") ?? "";
    const [password, setPassword] = useState("");
    const [confirmPassword, setConfirmPassword] = useState("");
    const [message, setMessage] = useState("");
    const [errorMessage, setErrorMessage] = useState(token ? "" : "The reset link is missing a token.");
    const [isLoading, setIsLoading] = useState(false);

    async function handleSubmit(event: FormEvent<HTMLFormElement>) {
        event.preventDefault();
        setErrorMessage("");
        setMessage("");

        if (!validateForm()) {
            return;
        }

        setIsLoading(true);
        // API contract for resetPassword: token proves ownership, newPassword is the replacement credential.
        const request: ResetPasswordRequest = {
            token,
            newPassword: password,
        };
        // PasswordRecoveryResult is a union; result.kind decides whether this is success or API/network error.
        const result: PasswordRecoveryResult = await authApi.resetPassword(request);
        setIsLoading(false);
        console.log(result)
        if (result.kind === "error") {
            setErrorMessage(`${result.code} ${result.title}: ${result.message}`);
            return;
        }

        setMessage(result.message);
        // Give the user time to read the success message before moving them back to login.
        window.setTimeout(() => {
            navigate("/login");
        }, 1500);
    }

    function validateForm(): boolean {
        if (!token) {
            setErrorMessage("The reset link is missing a token.");
            return false;
        }
        if (password.length < 5 || password.length > 64) {
            setErrorMessage("Password must be between 5 and 64 characters.");
            return false;
        }
        if (password !== confirmPassword) {
            setErrorMessage("Passwords must match before resetting.");
            return false;
        }
        return true;
    }

    return (
        <main className="flex min-h-screen items-center justify-center bg-[#fffaf0] px-4 py-12 text-stone-900">
            <PageMeta title={ROUTE_META.resetPassword.title} description={ROUTE_META.resetPassword.description} />
            <section className="w-full max-w-md rounded-md border border-amber-100 bg-white p-8 shadow-sm">
                <div className="mb-8 text-center">
                    <p className="text-sm font-semibold tracking-[0.28em] text-amber-700">NEW PASSWORD</p>
                    <h1 className="mt-3 text-3xl font-semibold text-stone-950">Choose a new password</h1>
                    <p className="mt-3 text-sm leading-6 text-stone-600">
                        Resetting your password will not sign you in automatically. Use the login page after success.
                    </p>
                </div>

                <form onSubmit={handleSubmit} className="space-y-6">
                    <div>
                        <label htmlFor="password" className="block text-sm font-semibold text-stone-800">
                            New password
                        </label>
                        <input
                            id="password"
                            value={password}
                            onChange={(event) => setPassword(event.target.value)}
                            name="password"
                            type="password"
                            required
                            autoComplete="new-password"
                            className="mt-2 block w-full rounded-md border border-amber-200 bg-[#fffdf7] px-3 py-2 text-sm text-stone-900 shadow-sm outline-none placeholder:text-stone-400 focus:border-amber-500 focus:ring-2 focus:ring-amber-500/20"
                        />
                    </div>

                    <div>
                        <label htmlFor="confirm-password" className="block text-sm font-semibold text-stone-800">
                            Confirm new password
                        </label>
                        <input
                            id="confirm-password"
                            value={confirmPassword}
                            onChange={(event) => setConfirmPassword(event.target.value)}
                            name="confirm-password"
                            type="password"
                            required
                            autoComplete="new-password"
                            className="mt-2 block w-full rounded-md border border-amber-200 bg-[#fffdf7] px-3 py-2 text-sm text-stone-900 shadow-sm outline-none placeholder:text-stone-400 focus:border-amber-500 focus:ring-2 focus:ring-amber-500/20"
                        />
                    </div>

                    <button
                        type="submit"
                        disabled={isLoading || !token}
                        className="flex w-full justify-center rounded-md bg-stone-900 px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700 disabled:cursor-not-allowed disabled:bg-stone-400"
                    >
                        {isLoading ? "Resetting..." : "Reset password"}
                    </button>
                </form>

                <div className="mt-4 text-center text-sm font-medium text-green-600">{message}</div>
                <div className="mt-4 text-center text-sm font-medium text-red-500">{errorMessage}</div>

                <p className="mt-6 text-center text-sm text-stone-600">
                    Need a new link?{" "}
                    <Link to="/forgot-password" className="font-semibold text-amber-700 hover:text-amber-800">
                        Request password reset
                    </Link>
                </p>
            </section>
        </main>
    );
}

export default ResetPasswordPage;
