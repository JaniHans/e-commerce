import {login} from "../auth/api.ts";
import type {LoginRequest, LoginResponse} from "../auth/types.ts";
import {useState} from "react";

function LoginPage() {

    const [username, setUserName] = useState('');
    const [password, setPassword] = useState('');

    const handleSubmit = async () => {

        const request : LoginRequest = {
            userNameOrEmail : username,
            password : password,
        };
        const response : LoginResponse = await login(request)
        console.log(response)

    }




    return (
        <div>
            <form onClick={handleSubmit} action="">
                <label htmlFor="username">Enter Username or Email</label>
                <input
                    type="text"
                    placeholder="username"
                    value={username}
                    onChange={(e) => setUserName(e.target.value)}
                    required
                />
                <label htmlFor="password">Enter Password</label>
                <input type="text"
                       placeholder="password"
                       value={password}
                       onChange={(e) => setPassword(e.target.value)}
                       required
                />
            </form>
        </div>
    );
}

export default LoginPage;