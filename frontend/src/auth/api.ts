import type {AuthResponse, AuthResult, LoginRequest, LoginResponse, RegisterRequest,} from "./types.ts";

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
        const data = response.json()
        console.log(data)
         if (!response.ok) {
             return { success : false, code : response.status, message : "Something went wrong", kind : "error"}
         }
        return data;
    } catch (e) {
        throw new Error("Invalid response");
    }
}

export async function register(request : RegisterRequest) : Promise<AuthResult> {
    try {
        const response: Response = await fetch(`${baseUrl}/auth/register`, {
            method : "POST",
            headers : {
                "Content-Type" : "application/json",
            },
            body: JSON.stringify(request),
        })
        const data = await response.json();

        if (!response.ok) {
            console.log(data)
                return { success : false, code : response.status, message : data.detail, kind : "error"}
        }
        return data;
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

export async function getUserData(id : string, authenticatedSession : LoginResponse) : Promise<any> {
    try {
        const response: Response = await fetch(`${baseUrl}/user/${id}`, {
            method: "GET",
            headers: {
                "Content-Type": "application/json",
                "Authorization": `${authenticatedSession.tokenType} ${authenticatedSession.accessToken}`
            },

        })
        return await response.json();
    } catch (e) {
        throw new Error("Could not fetch user data")
    }
}