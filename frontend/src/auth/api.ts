/**
 * Authentication and password-recovery API client.
 *
 * Wraps the shared axios httpClient and centralizes success/error handling in a
 * single handleResponse method, so each endpoint stays a concise 1-3 line call
 * and returns the discriminated-union result shapes the auth pages consume.
 */
import axios, { type AxiosResponse } from "axios";
import { httpClient } from "../axios/httpClient.ts";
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
    RegisterRequest,
    RegisterResponse,
    ResetPasswordRequest,
    ResetPasswordResponse,
} from "./types.ts";

/**
 * Type-safe client for the implemented `/api/auth/*` endpoints in openapi.yaml.
 */
class AuthApi {
    /**
     * Resolves a pending axios request into a mapped success value or a
     * normalized {@link ErrorResponse}.
     *
     * @param call - Pending axios request for the endpoint.
     * @param onSuccess - Maps the response body into the endpoint success shape.
     * @param fallbackTitle - Error title used when the server omits a problem title.
     * @returns The mapped success value, or an ErrorResponse on API/network failure.
     */
    private async handleResponse<TResponse, TResult>(
        call: Promise<AxiosResponse<TResponse>>,
        onSuccess: (data: TResponse) => TResult,
        fallbackTitle: string,
    ): Promise<TResult | ErrorResponse> {
        try {
            const { data } = await call;
            return onSuccess(data);
        } catch (error) {
            return this.toErrorResponse(error, fallbackTitle);
        }
    }

    /**
     * Converts an axios/network failure into the shared ErrorResponse contract.
     *
     * @param error - The thrown error, typically an AxiosError.
     * @param fallbackTitle - Title used when the server omits a problem title.
     * @returns A normalized ErrorResponse describing the failure.
     */
    private toErrorResponse(error: unknown, fallbackTitle: string): ErrorResponse {
        if (axios.isAxiosError(error) && error.response) {
            const problem = error.response.data as { title?: string; detail?: string };
            return {
                success: false,
                code: error.response.status,
                title: problem?.title ?? fallbackTitle,
                message: problem?.detail ?? "The server could not process the request",
                kind: "error",
            };
        }
        return {
            success: false,
            title: "Bad Gateway",
            code: 502,
            message: "The server returned an incomplete request",
            kind: "error",
        };
    }

    /**
     * Authenticates a user and, on success, sets the refresh cookie server-side.
     *
     * @param request - Username-or-email and password credentials.
     * @returns A login session, or an ErrorResponse on failure.
     */
    async login(request: LoginRequest): Promise<AuthResult> {
        return this.handleResponse<LoginResponse, LoginResponse>(
            httpClient.post("/auth/login", request),
            (data) => ({ ...data, kind: "login", message: "logging in..." }),
            "Login failed",
        );
    }

    /**
     * Registers a new account with an email and password.
     *
     * @param request - Email and password for the new account.
     * @returns The created account, or an ErrorResponse on failure.
     */
    async register(request: RegisterRequest): Promise<AuthResult> {
        return this.handleResponse<RegisterResponse, RegisterResponse>(
            httpClient.post("/auth/register", request),
            (data) => ({ ...data, kind: "register", message: "account created, redirecting..." }),
            "Registration failed",
        );
    }

    /**
     * Rotates the refresh cookie and issues a new access token.
     *
     * @returns A fresh access token payload.
     * @throws AxiosError when the refresh cookie is missing, invalid, or rejected.
     */
    async refresh(): Promise<AuthResponse> {
        const { data } = await httpClient.post<AuthResponse>("/auth/refresh");
        return data;
    }

    /**
     * Revokes the active refresh token and clears the refresh cookie.
     *
     * @returns A logout confirmation, or an ErrorResponse on failure.
     */
    async logout(): Promise<LogoutResponse | ErrorResponse> {
        return this.handleResponse<void, LogoutResponse>(
            httpClient.post("/auth/logout"),
            () => ({ success: true, kind: "logout" }),
            "Logout failed",
        );
    }

    /**
     * Requests a password reset link for the given email address.
     *
     * @param request - The account email to recover.
     * @returns A generic recovery acknowledgement, or an ErrorResponse on failure.
     */
    async requestPasswordReset(request: ForgotPasswordRequest): Promise<PasswordRecoveryResult> {
        return this.handleResponse<ForgotPasswordResponse, ForgotPasswordResponse>(
            httpClient.post("/auth/password/forgot", request),
            (data) => ({ success: true, message: data.message, kind: "forgot-password" }),
            "Password reset request failed",
        );
    }

    /**
     * Completes a password reset using a single-use reset token.
     *
     * @param request - The reset token and the replacement password.
     * @returns A reset confirmation, or an ErrorResponse on failure.
     */
    async resetPassword(request: ResetPasswordRequest): Promise<PasswordRecoveryResult> {
        return this.handleResponse<ResetPasswordResponse, ResetPasswordResponse>(
            httpClient.post("/auth/password/reset", request),
            (data) => ({ success: true, message: data.message, kind: "reset-password" }),
            "Password reset failed",
        );
    }
}

export const authApi = new AuthApi();
