import type {
    AuthResponse,
    AuthResult,
    LoginRequest,
    RegisterRequest,
} from "./types.ts";

const baseUrl =  import.meta.env.VITE_API_URL ? import.meta.env.VITE_API_URL : "http://localhost:8080/api"

export async function login(request : LoginRequest) : Promise<AuthResult>  {
    try {
        const response = await fetch(`${baseUrl}/auth/login`, {
            method : "POST",
            headers : {
                "Content-Type" : "application/json",
            },
            body: JSON.stringify(request),

        })
        const result = response.json()
        console.log(result)
         if (!response.ok) {
             return { status : false, code : response.status, message : "Something went wrong"}
         }
        return result;
    } catch (e) {
        throw new Error("Invalid response");
    }

}

export async function register(request : RegisterRequest) : Promise<AuthResult> {
    try {
        const response = await fetch(`${baseUrl}/auth/register`, {
            method : "POST",
            headers : {
                "Content-Type" : "application/json",
            },
            body: JSON.stringify(request),
        })
        const result = response.json()
        console.log(result)
        if (!response.ok) {
            return { status : false, code : response.status, message : "Something went wrong"}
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

