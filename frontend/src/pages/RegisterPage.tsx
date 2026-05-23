import { register} from "../auth/api.ts";
import {useState} from "react";
import type {AuthResult, RegisterRequest,} from "../auth/types.ts";
import * as React from "react";




function RegisterPage() {

    const [email, setEmail] = useState('');
    const [password, setPassword] = useState('');
    const [message, setMessage] = useState("");
    const [isLoading, setIsLoading] = useState(false);

    const handleSubmit = async (e: React.SyntheticEvent) => {

        e.preventDefault();

        setIsLoading(true);
        const request : RegisterRequest = {
            email : email,
            password : password,
        };
        const result : AuthResult  = await register(request)

        if (result.kind === "error") {
            //TODO error messaging
            //
            setMessage(result.message);
        }

        setTimeout(() => {
            setIsLoading(false)
        }, 3000)
    }

    return (
        <div className="flex min-h-screen flex-col items-center justify-center bg-[#fffaf0] px-4 py-12 text-stone-900 sm:px-6 lg:px-8">
            <div className="mb-5 flex flex-row items-center">
                <img src="/logo.svg" alt="logo" className="h-16 w-auto"/>
                <span className="mt-1 text-sm font-semibold tracking-[0.28em] text-stone-800">NaturalMente Amati</span>
            </div>
            <div className="mb-8 text-center">
                <h2 className="text-3xl font-semibold text-stone-950">Log in to your account</h2>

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
                                onChange={(e) => { setEmail(e.target.value)}}
                                name="email"
                                type="email"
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
                                onChange={(e) => { setPassword(e.target.value)}}
                                required
                                autoComplete="current-email"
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
                                onChange={(e) => { setPassword(e.target.value)}}
                                required
                                className="block w-full rounded-md border border-amber-200 bg-[#fffdf7] px-3 py-2 text-sm text-stone-900 shadow-sm outline-none placeholder:text-stone-400 focus:border-amber-500 focus:ring-2 focus:ring-amber-500/20"
                            />
                        </div>
                    </div>
                    <div>
                        <button
                            type="submit"
                            className="flex w-full justify-center rounded-md bg-stone-900 px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700 focus:outline-none focus:ring-2 focus:ring-amber-500 focus:ring-offset-2 focus:ring-offset-white">
                            Log in
                        </button>
                    </div>
                </form>
                <p className="mt-6 text-center text-sm text-stone-600">
                    Have an account?{' '}
                    <a href="/login" className="font-semibold text-amber-700 hover:text-amber-800">
                        Log in here
                    </a>
                </p>
                { isLoading ?  <div className="mt-4 text-center text-sm font-medium text-red-500">{message ? message : "Something went wrong"}</div> : <div></div>}

            </div>
        </div>
    );
}

export default RegisterPage;
