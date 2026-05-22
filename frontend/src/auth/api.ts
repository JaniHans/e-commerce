import type {AuthResponse, LoginRequest, LoginResponse, RegisterRequest, RegisterResponse} from "./types.ts";

const baseUrl =  import.meta.env.VITE_API_URL ? import.meta.env.VITE_API_URL : "http://localhost:8080/api"

export async function login(request : LoginRequest) : Promise<LoginResponse> {
    try {
        const response = await fetch(`${baseUrl}/auth/login`, {
            method : "POST",
            headers : {
                "Content-Type" : "application/json",
            },
            body: JSON.stringify(request),

        })
        if (!response.ok) {
            console.log(`Response status: ${response.status}, error : ${response.body}`)

        }
        return await response.json()

    } catch (e) {
        throw new Error("Invalid response");
    }
}

export async function register(request : RegisterRequest) : Promise<RegisterResponse> {
    try {
        const response = await fetch(`${baseUrl}/auth/register`, {
            method : "POST",
            headers : {
                "Content-Type" : "application/json",
            },
            body: JSON.stringify(request),

        })
        const result = await response.json();
        if (!response.ok) {
            console.log(`Response status: ${result.status}, error : ${result.detail}`)

        }
        return result;

    } catch (e) {
        throw new Error("Invalid response");
    }
}

export async function refresh() : Promise<AuthResponse> {
    try {
        const response = await fetch(`${baseUrl}/auth/refresh`, {
            method : "POST",
            headers : {
                "Content-Type" : "application/json",

            },
            credentials : "include",

        })
        if (!response.ok) {
            console.log(response.status)
            console.log(response.statusText)
        }
        return await response.json();

    } catch (e) {
        throw new Error("Invalid response");
    }
}

