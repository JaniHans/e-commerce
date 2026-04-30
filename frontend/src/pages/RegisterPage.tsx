import { register} from "../auth/api.ts";
import {useState} from "react";
import type { RegisterRequest, RegisterResponse} from "../auth/types.ts";


function RegisterPage() {

    const [username, setUserName] = useState('');
    const [password, setPassword] = useState('');

    const handleSubmit = async () => {

        const request : RegisterRequest = {
            userNameOrEmail : username,
            password : password,
        };
        const response : RegisterResponse = await register(request)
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

export default RegisterPage;