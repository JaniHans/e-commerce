import {authApi} from "../auth/api.ts";
import type {LoginRequest, LoginResult} from "../auth/types.ts";
import {useState} from "react";
import * as React from "react";
import {useAuth} from "../context/useAuth.ts";
import {Link, useNavigate} from "react-router";
import {googleRedirect} from "../auth/oAuth.ts";
import PageMeta from "../seo/PageMeta.tsx";
import { ROUTE_META } from "../seo/routeMeta.ts";

const ADMIN_AUTHORITY = "ADMIN";

function LoginPage() {

    const [username, setUserName] = useState('');
    const [password, setPassword] = useState('');
    const [message, setMessage] = useState('');
    const [errorMessage, setErrorMessage] = useState("");
    const [isLoading, setIsLoading] = useState(false);
    const context = useAuth();
    const navigate = useNavigate();

    /**
     *
     * @param input
     */
     function validateInput(input: string) : boolean {

        if (input === undefined || input === null) {
            setErrorMessage("Provide username before submitting a request")
            return false;
        }
        if (typeof input !== "string") {
            setErrorMessage("Only of type strings is allowed as a username")
            return false;
        }
        if (input.length < 3) {
            setErrorMessage("Username is too short. Minimum length is 3 characters")
            return false;
        }
        if (input.length > 64) {
            setErrorMessage("Username is too long. Maximum length is 64 characters");
            return false;
        }
        return true;
    }

    function validatePassword(password : string) : boolean {

        if (password === undefined || password === null) {
            setErrorMessage("Password is required")
            return false;
        }
        if (typeof password !== "string") {
            setErrorMessage("Only of type strings is allowed as a password")
            return false;
        }
        if (password.length < 5) {
            setErrorMessage("Password is too short. Minimum length is 5 characters")
            return false;
        }
        if (password.length > 64) {
            setErrorMessage("Password is too long. Maximum length is 64 characters");
            return false;
        }
        return true;
    }

    async function handleSubmit(event: React.SyntheticEvent<HTMLFormElement>) {
        event.preventDefault();

        if (!validateInput(username)) {
            return;
        }
        if (!validatePassword(password)) {
            return;
        }
        //!start loading
        setIsLoading(true);
        const requestObject : LoginRequest = {
            userNameOrEmail : username,
            password : password,
        };

        const data : LoginResult  = await authApi.login(requestObject)

            if (data.kind === "error") {
                setErrorMessage(`${data.code} ${data.title} : ${data.message}`);
                setIsLoading(false);
                setTimeout(() => {
                    setErrorMessage("");
                }, 4000)
                return;
            }
            if (data.kind === "two_factor_required") {
                // Do NOT populate the auth context here: the session is not authenticated yet.
                setIsLoading(false);
                navigate("/2fa/verify", { state: { challengeId: data.challengeId, expiresIn: data.expiresIn } });
                return;
            }
            if (data.kind === "login") {
                const session = data;
                context.login(session);
                setIsLoading(false);
                setMessage(data.message);
                const destination = session.adminTwoFactorEnrollmentRequired
                    ? "/account/security"
                    : session.authority === ADMIN_AUTHORITY
                        ? "/admin"
                        : "/";
                setTimeout(() => {
                    navigate(destination)
                }, 1500)
            }
    }

    /**
     * Enters guest browsing mode and lands on the home page.
     *
     * Guests can browse read-only storefront pages; account-creation and other
     * write actions remain gated behind authentication.
     */
    function handleContinueAsGuest(): void {
        context.continueAsGuest();
        navigate("/");
    }

    const redirect = googleRedirect;

    return (
        <main className="flex min-h-screen flex-col items-center justify-center bg-[#fffaf0] px-4 py-12 text-stone-900 sm:px-6 lg:px-8">
            <PageMeta title={ROUTE_META.login.title} description={ROUTE_META.login.description} />
            <div className="mb-8 text-center">
                <div className="mb-5 flex flex-col items-center">
                    <svg className="h-24 w-60" viewBox="0 0 320 200" fill="none" aria-hidden="true">
                        <g fill="#d2b78f" stroke="#2f2a24" strokeWidth="2.2" strokeLinejoin="round">
                            <polygon points="120,8 142,8 153,27 142,46 120,46 109,27"/>
                            <polygon points="200,8 222,8 233,27 222,46 200,46 189,27"/>
                            <polygon points="80,46 102,46 113,65 102,84 80,84 69,65"/>
                            <polygon points="120,46 142,46 153,65 142,84 120,84 109,65"/>
                            <polygon points="160,46 182,46 193,65 182,84 160,84 149,65"/>
                            <polygon points="200,46 222,46 233,65 222,84 200,84 189,65"/>
                            <polygon points="240,46 262,46 273,65 262,84 240,84 229,65"/>
                            <polygon points="40,84 62,84 73,103 62,122 40,122 29,103"/>
                            <polygon points="80,84 102,84 113,103 102,122 80,122 69,103"/>
                            <polygon points="120,84 142,84 153,103 142,122 120,122 109,103"/>
                            <polygon points="160,84 182,84 193,103 182,122 160,122 149,103"/>
                            <polygon points="200,84 222,84 233,103 222,122 200,122 189,103"/>
                            <polygon points="240,84 262,84 273,103 262,122 240,122 229,103"/>
                            <polygon points="280,84 302,84 313,103 302,122 280,122 269,103"/>
                            <polygon points="80,122 102,122 113,141 102,160 80,160 69,141"/>
                            <polygon points="120,122 142,122 153,141 142,160 120,160 109,141"/>
                            <polygon points="160,122 182,122 193,141 182,160 160,160 149,141"/>
                            <polygon points="200,122 222,122 233,141 222,160 200,160 189,141"/>
                            <polygon points="240,122 262,122 273,141 262,160 240,160 229,141"/>
                            <polygon points="160,160 182,160 193,179 182,198 160,198 149,179"/>
                        </g>
                        <text x="88" y="134" fill="#050505" fontFamily="'Bodoni 72', 'Bodoni MT', Didot, 'Times New Roman', serif" fontSize="118" fontStyle="italic" fontWeight="700" letterSpacing="-8">N</text>
                        <text x="183" y="134" fill="#050505" fontFamily="'Bodoni 72', 'Bodoni MT', Didot, 'Times New Roman', serif" fontSize="118" fontStyle="italic" fontWeight="700" letterSpacing="-8">A</text>
                    </svg>
                    <span className="mt-1 text-sm font-semibold tracking-[0.28em] text-stone-800">NaturalMente Amati</span>
                </div>
                <h1 className="text-3xl font-semibold text-stone-950">Log in to your account</h1>
            </div>
            <div className="w-full max-w-md rounded-md border border-amber-100 bg-white p-8 shadow-sm">
                <form onSubmit={handleSubmit} action="#" method="POST" id="login" className="space-y-6">
                    <div>
                        <label htmlFor="email" className="block text-sm font-semibold text-stone-800">
                            Email address
                        </label>
                        <div className="mt-2">
                            <input
                                id="email"
                                value={username}
                                onChange={(e) => {
                                    setUserName(e.target.value)
                                }}
                                name="email"
                                type="email"
                                required
                                autoComplete="email"
                                className="block w-full rounded-md border border-amber-200 bg-[#fffdf7] px-3 py-2 text-sm text-stone-900 shadow-sm outline-none placeholder:text-stone-400 focus:border-amber-500 focus:ring-2 focus:ring-amber-500/20"
                            />
                        </div>
                    </div>
                    <div>
                        <div className="flex items-center justify-between">
                            <label htmlFor="password" className="block text-sm font-semibold text-stone-800">
                                Password
                            </label>
                            <div>
                                <Link to="/forgot-password" className="text-sm font-semibold text-amber-700 hover:text-amber-800">
                                    Forgot password?
                                </Link>
                            </div>
                        </div>
                        <div className="mt-2">
                            <input
                                id="password"
                                value={password}
                                onChange={(e) => {
                                    setPassword(e.target.value)
                                }}
                                name="password"
                                type="password"
                                required
                                className="block w-full rounded-md border border-amber-200 bg-[#fffdf7] px-3 py-2 text-sm text-stone-900 shadow-sm outline-none placeholder:text-stone-400 focus:border-amber-500 focus:ring-2 focus:ring-amber-500/20"

                            />
                        </div>
                    </div>
                    {isLoading ?
                        <div role="status" className="flex w-full justify-center">
                            <svg aria-hidden="true" className="h-12 w-12 animate-spin fill-red-600 text-red-200"
                                 viewBox="0 0 100 101" fill="none" xmlns="http://www.w3.org/2000/svg">
                                <path
                                    d="M100 50.5908C100 78.2051 77.6142 100.591 50 100.591C22.3858 100.591 0 78.2051 0 50.5908C0 22.9766 22.3858 0.59082 50 0.59082C77.6142 0.59082 100 22.9766 100 50.5908ZM9.08144 50.5908C9.08144 73.1895 27.4013 91.5094 50 91.5094C72.5987 91.5094 90.9186 73.1895 90.9186 50.5908C90.9186 27.9921 72.5987 9.67226 50 9.67226C27.4013 9.67226 9.08144 27.9921 9.08144 50.5908Z"
                                    fill="currentColor"
                                />
                                <path
                                    d="M93.9676 39.0409C96.393 38.4038 97.8624 35.9116 97.0079 33.5539C95.2932 28.8227 92.871 24.3692 89.8167 20.348C85.8452 15.1192 80.8826 10.7238 75.2124 7.41289C69.5422 4.10194 63.2754 1.94025 56.7698 1.05124C51.7666 0.367541 46.6976 0.446843 41.7345 1.27873C39.2613 1.69328 37.813 4.19778 38.4501 6.62326C39.0873 9.04874 41.5694 10.4717 44.0505 10.1071C47.8511 9.54855 51.7191 9.52689 55.5402 10.0491C60.8642 10.7766 65.9928 12.5457 70.6331 15.2552C75.2735 17.9648 79.3347 21.5619 82.5849 25.841C84.9175 28.9121 86.7997 32.2913 88.1811 35.8758C89.083 38.2158 91.5421 39.6781 93.9676 39.0409Z"
                                    fill="currentFill"/>
                            </svg>
                            <span className="sr-only">Loading...</span>
                        </div>

                        : <button
                            id="login"
                            type="submit"
                            className="flex w-full justify-center rounded-md bg-stone-900 px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700 focus:outline-none focus:ring-2 focus:ring-amber-500 focus:ring-offset-2 focus:ring-offset-white"
                        >
                            Log in
                        </button>

                    }

                    <div className="mt-4 text-center text-sm font-medium text-green-500">{message}</div>
                    <div className="mt-4 text-center text-sm font-medium text-red-500">{errorMessage}</div>
                </form>
                <div className="px-6 sm:px-0 max-w-sm">
                    <div className="px-6 sm:px-0 max-w-sm">
                        <button
                            onClick={redirect}
                            type="button"
                                className="py-2 px-4 max-w-md flex justify-center items-center bg-gray-600 hover:bg-gray-700 focus:ring-gray-500 focus:ring-offset-gray-200 text-white w-full transition ease-in duration-200 text-center text-base font-semibold shadow-md focus:outline-none focus:ring-2 focus:ring-offset-2 rounded-lg">
                            <svg className="mr-2 -ml-1 w-4 h-4" aria-hidden="true" focusable="false" data-prefix="fab"
                                 data-icon="google" role="img" xmlns="http://www.w3.org/2000/svg" viewBox="0 0 488 512">
                                <path fill="currentColor"
                                      d="M488 261.8C488 403.3 391.1 504 248 504 110.8 504 0 393.2 0 256S110.8 8 248 8c66.8 0 123 24.5 166.3 64.9l-67.5 64.9C258.5 52.6 94.3 116.6 94.3 256c0 86.5 69.1 156.6 153.7 156.6 98.2 0 135-70.4 140.8-106.9H248v-85.3h236.1c2.3 12.7 3.9 24.9 3.9 41.4z"></path>
                            </svg>
                            Log in with Google
                        </button>
                    </div>
                </div>
                <button
                    onClick={handleContinueAsGuest}
                    type="button"
                    className="mt-4 flex w-full items-center justify-center rounded-md border border-amber-200 bg-white px-4 py-2.5 text-sm font-semibold text-stone-800 shadow-sm transition hover:bg-amber-50 focus:outline-none focus:ring-2 focus:ring-amber-500 focus:ring-offset-2 focus:ring-offset-white"
                >
                    Continue as a guest
                </button>
                <p className="mt-6 text-center text-sm text-stone-600">
                    Not a member?{' '}
                    <a href="/register" className="font-semibold text-amber-700 hover:text-amber-800">
                        Sign Up Here
                    </a>
                </p>

            </div>
        </main>
    );
}

export default LoginPage;
