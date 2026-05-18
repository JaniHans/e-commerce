import {login} from "../auth/api.ts";
import type {LoginRequest, LoginResponse} from "../auth/types.ts";
import {useState} from "react";
import * as React from "react";

function LoginPage() {

    const [username, setUserName] = useState('');
    const [password, setPassword] = useState('');


    async function handleSubmit(event: React.SyntheticEvent<HTMLFormElement>) {
        event.preventDefault();

        const request : LoginRequest = {
            userNameOrEmail : username,
            password : password,
        };
        try {
            const response : LoginResponse  = await login(request)
            console.log(response)
        } catch (e) {
            console.log(e)
        }
    }

    return (
        <div>
            <div>
                <h2>Log in to your account</h2>
            </div>
            <div>
                <form onSubmit={handleSubmit} action="#" method="POST" id="login">
                    <div>
                        <label htmlFor="email">
                            Email address
                        </label>
                        <div>
                            <input
                                id="email"
                                value={username}
                                onChange={(e) => { setUserName(e.target.value)}}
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
                                value={password}
                                onChange={(e) => { setPassword(e.target.value)}}
                                name="password"
                                type="password"
                                required
                                autoComplete="current-password"
                            />
                        </div>
                    </div>
                    <div>
                        <button
                            id="login"
                            type="submit"
                        >
                            Log in
                        </button>
                    </div>
                </form>

                <p>
                    Not a member?{' '}
                    <a href="/register">
                        Sign Up Here
                    </a>
                </p>

            </div>
        </div>
    );
}

export default LoginPage;
