import type {
    AuthResponse,
    AuthResult,
    ErrorResponse,
    ForgotPasswordRequest,
    ForgotPasswordResponse,
    LoginRequest,
    LoginResponse,
    LogoutResponse,
    PasswordRecoveryResult,
    ProblemDetail,
    RegisterRequest,
    ResetPasswordRequest,
    ResetPasswordResponse,
} from "./types.ts";

const baseUrl = import.meta.env.VITE_API_URL ? String(import.meta.env.VITE_API_URL) : "http://localhost:8080/api";

export async function login(request: LoginRequest): Promise<AuthResult> {
    try {
        const response = await fetch(`${baseUrl}/auth/login`, {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
            },
            body: JSON.stringify(request),
            credentials: "include",
        });
        const body = await readJsonBody(response);
        if (!response.ok) {
            return problemResponse(response, body, "Login failed");
        }
        return {
            // The backend sends the session fields; the frontend adds kind/message for AuthResult branching.
            ...(body as Omit<LoginResponse, "kind" | "message">),
            kind: "login",
            message: "logging in...",
        };
    } catch (error) {
        return networkErrorResponse(error);
    }
}

export async function register(request: RegisterRequest): Promise<AuthResult> {
    try {
        const response = await fetch(`${baseUrl}/auth/register`, {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
            },
            body: JSON.stringify(request),
        });
        const body = await readJsonBody(response);

        if (!response.ok) {
            return problemResponse(response, body, "Registration failed");
        }
        return {
            // Treat the backend body as the register payload, then add frontend-only status fields below.
            ...(body as Omit<RegisterResponseShape, "kind" | "message">),
            kind: "register",
            message: "account created, redirecting...",
        };
    } catch (error) {
        return networkErrorResponse(error);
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
        const body = await readJsonBody(response);
        console.log(response)
        console.log(body)
        if (!response.ok) {
            return problemResponse(response, body, "Password reset request failed");
        }
        return {
            // The API body already has message/success; kind is added here so callers can switch on result.kind.
            ...(body as Omit<ForgotPasswordResponse, "kind">),
            kind: "forgotPassword",
        };
    } catch (error) {
        return networkErrorResponse(error);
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
        const body = await readJsonBody(response);
        if (!response.ok) {
            return problemResponse(response, body, "Password reset failed");
        }
        return {
            // The API body already has message/success; kind identifies this success branch in the union type.
            ...(body as Omit<ResetPasswordResponse, "kind">),
            kind: "resetPassword",
        };
    } catch (error) {
        return networkErrorResponse(error);
    }
}

export async function refresh(): Promise<AuthResponse> {
    try {
        const response = await fetch(`${baseUrl}/auth/refresh`, {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
            },
            credentials: "include",
        });
        if (!response.ok) {
            throw new Error(`Refresh failed with HTTP ${response.status}`);
        }
        return await response.json() as AuthResponse;
    } catch (error) {
        // The second argument preserves the original thrown value as error.cause for debugging/logging.
        throw new Error("Invalid response", { cause: error });
    }
}

export async function logout(): Promise<LogoutResponse | ErrorResponse> {
    try {
        const response = await fetch(`${baseUrl}/auth/logout`, {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
            },
            credentials: "include",
        });
        if (!response.ok) {
            const body = await readJsonBody(response);
            return problemResponse(response, body, "Logout failed");
        }
        return { success: true, kind: "logout" };
    } catch (error) {
        return networkErrorResponse(error);
    }
}

export async function getUserData(authenticatedSession: LoginResponse): Promise<unknown> {
    try {
        const response = await fetch(`${baseUrl}/user/${authenticatedSession.id}`, {
            method: "GET",
            headers: {
                "Content-Type": "application/json",
                "Authorization": `${authenticatedSession.tokenType} ${authenticatedSession.accessToken}`,
            },
        });
        return await response.json() as unknown;
    } catch (error) {
        // Error(message, { cause }) wraps this failure while keeping the original error attached.
        throw new Error("Could not fetch user data", { cause: error });
    }
}

type RegisterResponseShape = {
    id: string;
    email: string;
    createdAt?: string;
    success: boolean;
    authority: string;
};

async function readJsonBody(response: Response): Promise<unknown> {
    const text = await response.text();
    if (text.length === 0) {
        return {};
    }
    return JSON.parse(text) as unknown;
}

function problemResponse(response: Response, body: unknown, fallbackTitle: string): ErrorResponse {
    const problem = isProblemDetail(body) ? body : undefined;
    return {
        success: false,
        code: response.status,
        title: problem?.title ?? fallbackTitle,
        message: problem?.detail ?? "The server could not process the request",
        kind: "error",
    };
}

function networkErrorResponse(error: unknown): ErrorResponse {
    const detail = error instanceof Error ? error.message : "The server returned an incomplete request";
    return {
        success: false,
        title: "Bad Gateway",
        code: 502,
        message: detail,
        kind: "error",
    };
}

function isProblemDetail(value: unknown): value is ProblemDetail {
    return typeof value === "object" && value !== null;
}
