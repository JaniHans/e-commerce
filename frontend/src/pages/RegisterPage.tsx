import { register} from "../auth/api.ts";
import {useState} from "react";
import type { RegisterRequest, RegisterResponse} from "../auth/types.ts";


function RegisterPage() {

    const [email, setEmail] = useState('');
    const [password, setPassword] = useState('');
    const [message, setMessage] = useState("");
    // const [loading, setLoading] = useState(false);

    const handleSubmit = async () => {

        const request : RegisterRequest = {
            email : email,
            password : password,
        };
        const response : RegisterResponse = await register(request)

        console.log(response)
        setMessage(response.message)

    }

    return (
        <div className="flex min-h-screen flex-col justify-center bg-[#f7f3eb] px-6 py-12 lg:px-8">
            <div className="sm:mx-auto sm:w-full sm:max-w-sm">
                {/*<img*/}
                {/*    alt="Your Company"*/}
                {/*    className="mx-auto h-10 w-auto"*/}
                {/*/>*/}
                <h2 className="mt-10 text-center text-2xl/9 font-bold tracking-tight text-stone-900">Log in to your account</h2>
            </div>
            <div className="mt-10 sm:mx-auto sm:w-full sm:max-w-sm">
                <form action="#" method="POST" className="space-y-6">
                    <div>
                        <label htmlFor="email" className="block text-sm/6 font-medium text-stone-700">
                            Email address
                        </label>
                        <div className="mt-2">
                            <input
                                id="email"
                                value={email}
                                onChange={(e) => { setEmail(e.target.value)}}
                                name="email"
                                type="email"
                                required
                                autoComplete="email"
                                className="block w-full rounded-2xl border border-[#d7c3a5] bg-white px-4 py-2.5 text-base text-stone-900 outline-none placeholder:text-stone-400 focus:ring-2 focus:ring-[#c8a97e] sm:text-sm/6"
                            />
                        </div>
                    </div>
                    <div>
                        <div className="flex items-center justify-between">
                            <label htmlFor="password" className="block text-sm/6 font-medium text-stone-700">
                                Password
                            </label>
                            <div className="text-sm">
                                <a href="#" className="font-semibold text-[#9b6f3f] hover:text-[#7e5730]">
                                    Forgot password?
                                </a>
                            </div>
                        </div>
                        <div className="mt-2">
                            <input
                                id="password"
                                name="password"
                                type="password"
                                value={email}
                                onChange={(e) => { setPassword(e.target.value)}}
                                required
                                autoComplete="current-password"
                                className="block w-full rounded-2xl border border-[#d7c3a5] bg-white px-4 py-2.5 text-base text-stone-900 outline-none placeholder:text-stone-400 focus:ring-2 focus:ring-[#c8a97e] sm:text-sm/6"
                            />
                        </div>
                    </div>
                    <div>
                        <button
                            onClick={handleSubmit}
                            type="submit"
                            className="flex w-full justify-center rounded-2xl bg-[#1f1a17] px-3 py-2.5 text-sm/6 font-semibold text-[#f7f3eb] hover:bg-[#342a24] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#c8a97e]">
                            Log in
                        </button>
                    </div>
                </form>
                <p className="mt-10 text-center text-sm/6 text-stone-500">
                    Have an account?{' '}
                    <a href="/login" className="font-semibold text-[#9b6f3f] hover:text-[#7e5730]">
                        Log in here
                    </a>
                </p>
                <div>{message}</div>
            </div>
        </div>
    );
}

export default RegisterPage;
