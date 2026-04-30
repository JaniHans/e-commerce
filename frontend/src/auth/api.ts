import type {LoginRequest, LoginResponse, RegisterRequest, RegisterResponse} from "./types.ts";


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
        console.log(response.json())
        return await response.json();

    } catch (e) {
        throw new Error("Invalid response");
    }
}

export async function register(request : RegisterRequest) : Promise<RegisterResponse> {
    try {
        const response = await fetch('http://localhost:8080/api/auth/signup', {
            method : "POST",
            headers : {
                "Content-Type" : "application/json",
            },
            body: JSON.stringify(request),

        })
        if (!response.ok) {
            throw new Error("Invalid response");
        }
        console.log(response.json())
        return await response.json();

    } catch (e) {
        throw new Error("Invalid response");
    }
}

