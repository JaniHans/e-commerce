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
        <div>

            <div>
                <h2>Log in to your account</h2>
            </div>
            <div>
                <form action="#" method="POST">
                    <div>
                        <label htmlFor="email">
                            Email address
                        </label>
                        <div>
                            <input
                                id="email"
                                value={email}
                                onChange={(e) => { setEmail(e.target.value)}}
                                name="email"
                                type="email"
                                required
                                autoComplete="email"
                            />
                        </div>
                    </div>
                    <div>
                        <div>
                            <label htmlFor="password">
                                Password
                            </label>
                            <div>
                                <a href="#">
                                    Forgot password?
                                </a>
                            </div>
                        </div>
                        <div>
                            <input
                                id="password"
                                name="password"
                                type="password"
                                value={email}
                                onChange={(e) => { setPassword(e.target.value)}}
                                required
                                autoComplete="current-password"
                            />
                        </div>
                    </div>
                    <div>
                        <button
                            onClick={handleSubmit}
                            type="submit">
                            Log in
                        </button>
                    </div>
                </form>
                <p>
                    Have an account?{' '}
                    <a href="/login">
                        Log in here
                    </a>
                </p>
                <div>{message}</div>
            </div>
        </div>
    );
}

export default RegisterPage;
