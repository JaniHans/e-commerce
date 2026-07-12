import { authApi } from "../auth/api.ts";
import {useState} from "react";
import type {AuthResult, RegisterRequest,} from "../auth/types.ts";
import * as React from "react";
import {useNavigate} from "react-router";
import { googleRedirect } from "../auth/oAuth.ts";
import { captchaProvider } from "../security/captcha/provider.ts";

function RegisterPage() {

    const [email, setEmail] = useState('');
    const [password, setPassword] = useState('');
    const [rePassword, setRePassword] = useState("");
    const [message, setMessage] = useState("");
    const [errorMessage, setErrorMessage] = useState("");
    const [isLoading, setIsLoading] = useState(false);
    const navigate = useNavigate();

    /**
     *
     * @param input
     */
    function validateEmail(input: string) : boolean {

        if (input === undefined || input === null) {
            setErrorMessage("Provide email before submitting a request")
            return false;
        }
        if (typeof input !== "string") {
            setErrorMessage("Only of type strings is allowed as a email")
            return false;
        }
        if (input.length < 3) {
            setErrorMessage("Email is too short. Minimum length is 7 characters")
            return false;
        }
        if (input.length > 64) {
            setErrorMessage("Email is too long. Maximum length is 64 characters");
            return false;
        }
        return true;
    }

    function validatePassword(password : string, passwordTwo: string) : boolean {

        if (password !== passwordTwo) {
            setErrorMessage("Passwords are not matching");
            return false;
        }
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

    const handleSubmit = async (e: React.SyntheticEvent) => {
        e.preventDefault();

        if (!validateEmail(email)) {
            return;
        }
        if (!validatePassword(password, rePassword)) {
            return;
        }

        //!start loading
        setIsLoading(true);
        let captchaToken: string | undefined;
        try {
            captchaToken = await captchaProvider.execute("register");
            // #region agent log
            fetch('http://127.0.0.1:7426/ingest/6a60227b-5432-4488-b50e-adcda68e8cbd',{method:'POST',headers:{'Content-Type':'application/json','X-Debug-Session-Id':'2ee3f2'},body:JSON.stringify({sessionId:'2ee3f2',location:'RegisterPage.tsx:handleSubmit:after-execute',message:'execute resolved',data:{hasToken:!!captchaToken,tokenLength:captchaToken?.length??0,hostname:window.location.hostname},timestamp:Date.now(),hypothesisId:'B,D'})}).catch(()=>{});
            // #endregion
        } catch (captchaError) {
            console.log(captchaError)
            // #region agent log
            fetch('http://127.0.0.1:7426/ingest/6a60227b-5432-4488-b50e-adcda68e8cbd',{method:'POST',headers:{'Content-Type':'application/json','X-Debug-Session-Id':'2ee3f2'},body:JSON.stringify({sessionId:'2ee3f2',location:'RegisterPage.tsx:handleSubmit:captcha-catch',message:'captcha execute threw',data:{error:String(captchaError),hostname:window.location.hostname,origin:window.location.origin},timestamp:Date.now(),hypothesisId:'A,C,E'})}).catch(()=>{});
            // #endregion
            setIsLoading(false);
            setErrorMessage("CAPTCHA verification could not be started. Try again.");
            return;
        }
        const requestObject : RegisterRequest = {
            email : email,
            password : password,
            captchaToken: captchaToken,
        };
        console.log(requestObject)
        const data : AuthResult  = await authApi.register(requestObject)

        if (data.kind === "error") {

            setErrorMessage(`${data.code} ${data.title} : ${data.message}`);
            setTimeout(() => {
                //!stop loading
                setIsLoading(false);
                setErrorMessage("");
            }, 3000)
            return;
        }

        setIsLoading(false);
        setMessage(data.message);
        setTimeout(() => {
                setMessage("");
            //!stop loading
            setIsLoading(false);
            navigate("/login");
            }, 2000)
    }
    const redirect = googleRedirect;

    return (
        <div className="flex min-h-screen flex-col items-center justify-center bg-[#fffaf0] px-4 py-12 text-stone-900 sm:px-6 lg:px-8">
            <div className="mb-5 flex flex-row items-center">
                <img src="/logo.svg" alt="logo" className="h-16 w-auto"/>
                <span className="mt-1 text-sm font-semibold tracking-[0.28em] text-stone-800">NaturalMente Amati</span>
            </div>
            <div className="mb-8 text-center">
                <h2 className="text-3xl font-semibold text-stone-950">Sign up</h2>

            </div>
            <div className="w-full max-w-md rounded-md border border-amber-100 bg-white p-8 shadow-sm">
                <form onSubmit={handleSubmit}
                      className="space-y-6">
                    <div>
                        <label htmlFor="email" className="block text-sm font-semibold text-stone-800">
                            Email address
                        </label>
                        <div className="mt-2">
                            <input
                                id="email"
                                onChange={(e) => {
                                    setEmail(e.target.value)
                                }}
                                name="email"
                                type="email"
                                autoComplete="email"
                                required
                                className="block w-full rounded-md border border-amber-200 bg-[#fffdf7] px-3 py-2 text-sm text-stone-900 shadow-sm outline-none placeholder:text-stone-400 focus:border-amber-500 focus:ring-2 focus:ring-amber-500/20"
                            />
                        </div>
                    </div>
                    <div>
                        <div className="flex items-center justify-between">
                            <label htmlFor="password" className="block text-sm font-semibold text-stone-800">
                                Password
                            </label>
                        </div>
                        <div className="mt-2">
                            <input
                                id="password"
                                name="password"
                                type="password"
                                onChange={(e) => {
                                    setPassword(e.target.value)
                                }}
                                required
                                className="block w-full rounded-md border border-amber-200 bg-[#fffdf7] px-3 py-2 text-sm text-stone-900 shadow-sm outline-none placeholder:text-stone-400 focus:border-amber-500 focus:ring-2 focus:ring-amber-500/20"
                            />
                        </div>
                    </div>
                    <div>
                        <div className="flex items-center justify-between">
                            <label htmlFor="re-password" className="block text-sm font-semibold text-stone-800">
                                Re-enter Password
                            </label>
                        </div>
                        <div className="mt-2">
                            <input
                                id="re-password"
                                name="re-password"
                                type="password"
                                onChange={(e) => {
                                    setRePassword(e.target.value)
                                }}
                                required
                                className="block w-full rounded-md border border-amber-200 bg-[#fffdf7] px-3 py-2 text-sm text-stone-900 shadow-sm outline-none placeholder:text-stone-400 focus:border-amber-500 focus:ring-2 focus:ring-amber-500/20"
                            />
                        </div>
                    </div>
                    {isLoading ?
                        <div className="flex w-full justify-center">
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
                            id="register"
                            type="submit"
                            className="flex w-full justify-center rounded-md bg-stone-900 px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700 focus:outline-none focus:ring-2 focus:ring-amber-500 focus:ring-offset-2 focus:ring-offset-white"
                        >
                            Sign up
                        </button>}

                    <div className="mt-4 text-center text-sm font-medium text-green-500">{message}</div>
                    <div className="mt-4 text-center text-sm font-medium text-red-500">{errorMessage}</div>


                </form>
                <button
                    onClick={redirect}
                    type="button"
                        className="py-2 px-4 max-w-md flex justify-center items-center bg-gray-600 hover:bg-gray-700 focus:ring-gray-500 focus:ring-offset-gray-200 text-white w-full transition ease-in duration-200 text-center text-base font-semibold shadow-md focus:outline-none focus:ring-2 focus:ring-offset-2 rounded-lg">
                    <svg className="mr-2 -ml-1 w-4 h-4" aria-hidden="true" focusable="false" data-prefix="fab"
                         data-icon="google" role="img" xmlns="http://www.w3.org/2000/svg" viewBox="0 0 488 512">
                        <path fill="currentColor"
                              d="M488 261.8C488 403.3 391.1 504 248 504 110.8 504 0 393.2 0 256S110.8 8 248 8c66.8 0 123 24.5 166.3 64.9l-67.5 64.9C258.5 52.6 94.3 116.6 94.3 256c0 86.5 69.1 156.6 153.7 156.6 98.2 0 135-70.4 140.8-106.9H248v-85.3h236.1c2.3 12.7 3.9 24.9 3.9 41.4z"></path>
                    </svg>
                    Sign up with Google
                </button>
                <p className="mt-6 text-center text-sm text-stone-600">
                    Have an account?{' '}
                    <a href="/login" className="font-semibold text-amber-700 hover:text-amber-800">
                        Log in
                    </a>
                </p>

            </div>
        </div>
    );
}

export default RegisterPage;
