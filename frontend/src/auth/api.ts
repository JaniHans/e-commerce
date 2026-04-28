import type {LoginRequest, LoginResponse} from "./types.ts";


export async function login(request : LoginRequest) : Promise<LoginResponse> {
    try {
        const response = await fetch('http://localhost:8080/api/auth/login', {
            method : "POST",
            headers : {
                "Content-Type" : "application/json",
            },
            body: JSON.stringify(request),

        })
        if (!response.ok) {
            throw new Error("Invalid response");
        }
        return await response.json();

    } catch (e) {
        throw new Error("Invalid response");
    }
}

