import type {
    AuthResponse,
    AuthResult,
    ForgotPasswordRequest,
    LoginRequest,
    LoginResponse,
    PasswordRecoveryResult,
    RegisterRequest,
    ResetPasswordRequest,
} from "./types.ts";

const baseUrl = import.meta.env.VITE_API_URL
    ? String(import.meta.env.VITE_API_URL)
    : "http://localhost:8080/api";


export async function login(request : LoginRequest) : Promise<AuthResult>  {

    try {
        const response = await fetch(`${baseUrl}/auth/login`, {
            method : "POST",
            headers : {
                "Content-Type" : "application/json",
            },
            body: JSON.stringify(request),
            credentials : "include",
        })
        const body = await response.json();
        if (!response.ok) {
            return {
                success : false,
                code : response.status,
                title : body?.title ?? "Login failed",
                message : body?.detail?? "The server could not process the request",
                kind : "error"
            }

        }
        console.log(body)
        body["kind"] = "login";
        body["message"] = "logging in..."
        return body;
    } catch (e) {
        return {
            success : false,
            title : "Bad Gateway",
            code : 502,
            message: "The server returned an incomplete request",
            kind : "error"
        }
    }
}

export async function register(request : RegisterRequest) : Promise<AuthResult> {
    try {
        const response: Response = await fetch(`${baseUrl}/auth/register`, {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
            },
            body: JSON.stringify(request),

        })
        const data = await response.json();

        if (!response.ok) {
            console.log(data)
            return {
                success: false,
                code: response.status,
                title: data.title,
                message: data.detail,
                kind: "error"
            }
        }
        data["kind"] = "register";
        data["message"] = "account created, redirecting..."
        return data;

    } catch (e) {
        return {
            success: false,
            title: "Bad Gateway",
            code: 502,
            message: "The server returned an incomplete request",
            kind: "error"
        };
    }
}

export async function refresh() : Promise<AuthResponse> {
    try {
        const response = await fetch(`${baseUrl}/auth/refresh`, {
            method : "POST",
            headers : {
                "Content-Type" : "application/json",
            },
            credentials : "include", // it's about storing and sending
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

export async function logout() : Promise<any>  {

    try {
        const response = await fetch(`${baseUrl}/auth/logout`, {
            method : "POST",
            headers : {
                "Content-Type" : "application/json",
            },
            credentials : "include",
        })
        console.log(response)
        let data = await response.json();
        console.log(data)
        if (!response.ok) {
            return { success : false, code : response.status, title : data.title, message : data.detail, kind : "error"}
        }

    } catch (e) {
        throw new Error("Invalid response");
    }
}

export async function getUserData(authenticatedSession : LoginResponse) : Promise<any> {
    try {
        const response: Response = await fetch(`${baseUrl}/user/${authenticatedSession.id}`, {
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

export async function requestPasswordReset(request: ForgotPasswordRequest): Promise<PasswordRecoveryResult> {
    try {
        const response = await fetch(`${baseUrl}/auth/password/forgot`, {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
            },
            body: JSON.stringify(request),
        });
        const body = await response.json();
        if (!response.ok) {
            return {
                success: false,
                code: response.status,
                title: body?.title ?? "Password reset request failed",
                message: body?.detail ?? "The server could not process the request",
                kind: "error",
            };
        }

        return {
            success: true,
            message: body.message,
            kind: "forgot-password",
        };
    } catch (e) {
        return {
            success: false,
            title: "Bad Gateway",
            code: 502,
            message: "The server returned an incomplete request",
            kind: "error",
        };
    }
}

export async function resetPassword(request: ResetPasswordRequest): Promise<PasswordRecoveryResult> {
    try {
        const response = await fetch(`${baseUrl}/auth/password/reset`, {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
            },
            body: JSON.stringify(request),
        });
        const body = await response.json();
        if (!response.ok) {
            return {
                success: false,
                code: response.status,
                title: body?.title ?? "Password reset failed",
                message: body?.detail ?? "The server could not process the request",
                kind: "error",
            };
        }

        return {
            success: true,
            message: body.message,
            kind: "reset-password",
        };
    } catch (e) {
        return {
            success: false,
            title: "Bad Gateway",
            code: 502,
            message: "The server returned an incomplete request",
            kind: "error",
        };
    }
}
