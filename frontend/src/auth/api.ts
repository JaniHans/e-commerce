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
    LoginApiResponse,
    LoginRequest,
    LoginResponse,
    LoginResult,
    LogoutResponse,
    PasswordRecoveryResult,
    RecoveryCodesResponse,
    RegisterRequest,
    RegisterResponse,
    ResetPasswordRequest,
    ResetPasswordResponse,
    TwoFactorConfirmResult,
    TwoFactorRequiredResponse,
    TwoFactorSetupResponse,
    TwoFactorSetupResult,
    TwoFactorStatusResult,
    TwoFactorVerifyRequest,
    TwoFactorVerifyResult,
} from "./types.ts";
import { greetingFirstName } from "./greetingName.ts";

/**
 * Builds an Authorization header for endpoints protected by the in-memory app access token.
 *
 * @param accessToken - The bearer access token from the current session.
 * @returns An axios request config carrying the Authorization header.
 */
function bearer(accessToken: string): { headers: { Authorization: string } } {
    return { headers: { Authorization: `Bearer ${accessToken}` } };
}

/**
 * Maps a login/2FA payload into the in-memory session, using first name only for Welcome.
 */
function toLoginSession(data: LoginApiResponse): LoginResponse {
    return {
        ...data,
        kind: "login",
        message: "logging in...",
        adminTwoFactorEnrollmentRequired: data.adminTwoFactorEnrollmentRequired === true,
        displayName: greetingFirstName(data.firstName),
    };
}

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
    async login(request: LoginRequest): Promise<LoginResult> {
        return this.handleResponse<LoginApiResponse, LoginResponse | TwoFactorRequiredResponse>(
            httpClient.post("/auth/login", request),
            (data) =>
                data.twoFactorRequired && data.challengeId
                    ? { kind: "two_factor_required", challengeId: data.challengeId, expiresIn: data.expiresIn }
                    : toLoginSession(data),
            "Login failed",
        );
    }

    /**
     * Submits the second factor for a pending login challenge.
     *
     * @param request - The challenge id and a TOTP or recovery code.
     * @returns A full login session on success, or an ErrorResponse on failure.
     */
    async verifyTwoFactor(request: TwoFactorVerifyRequest): Promise<TwoFactorVerifyResult> {
        return this.handleResponse<LoginApiResponse, LoginResponse>(
            httpClient.post("/auth/2fa/verify", request),
            (data) => toLoginSession(data),
            "Verification failed",
        );
    }

    /**
     * Starts TOTP enrollment for the authenticated user.
     *
     * @param accessToken - The current session access token.
     * @returns Provisioning data for the authenticator app, or an ErrorResponse.
     */
    async setupTotp(accessToken: string): Promise<TwoFactorSetupResult> {
        return this.handleResponse<Omit<TwoFactorSetupResponse, "kind">, TwoFactorSetupResponse>(
            httpClient.post("/account/2fa/totp/setup", null, bearer(accessToken)),
            (data) => ({ ...data, kind: "two_factor_setup" }),
            "Could not start two-factor setup",
        );
    }

    /**
     * Confirms TOTP enrollment with a first valid code and returns recovery codes once.
     *
     * @param accessToken - The current session access token.
     * @param code - The 6-digit code from the authenticator app.
     * @returns Recovery codes on success, or an ErrorResponse.
     */
    async confirmTotp(accessToken: string, code: string): Promise<TwoFactorConfirmResult> {
        return this.handleResponse<Omit<RecoveryCodesResponse, "kind">, RecoveryCodesResponse>(
            httpClient.post("/account/2fa/totp/confirm", { code }, bearer(accessToken)),
            (data) => ({ recoveryCodes: data.recoveryCodes, kind: "recovery_codes" }),
            "Could not confirm two-factor setup",
        );
    }

    /**
     * Disables TOTP after re-authenticating with a current valid code.
     *
     * @param accessToken - The current session access token.
     * @param code - The 6-digit code from the authenticator app.
     * @returns A successful logout-style acknowledgement, or an ErrorResponse.
     */
    async disableTotp(accessToken: string, code: string): Promise<{ success: true } | ErrorResponse> {
        return this.handleResponse<void, { success: true }>(
            httpClient.post("/account/2fa/totp/disable", { code }, bearer(accessToken)),
            () => ({ success: true }),
            "Could not disable two-factor authentication",
        );
    }

    /**
     * Regenerates recovery codes after re-authenticating with a current valid code.
     * Invalidates all previously issued (unused) codes.
     *
     * @param accessToken - The current session access token.
     * @param code - The 6-digit code from the authenticator app.
     * @returns Freshly generated recovery codes, to be shown exactly once, or an ErrorResponse.
     */
    async regenerateRecoveryCodes(accessToken: string, code: string): Promise<TwoFactorConfirmResult> {
        return this.handleResponse<Omit<RecoveryCodesResponse, "kind">, RecoveryCodesResponse>(
            httpClient.post("/account/2fa/recovery-codes", { code }, bearer(accessToken)),
            (data) => ({ recoveryCodes: data.recoveryCodes, kind: "recovery_codes" }),
            "Could not regenerate recovery codes",
        );
    }

    /**
     * Reads whether the authenticated user has an enabled second factor.
     *
     * @param accessToken - The current session access token.
     * @returns The 2FA status, or an ErrorResponse.
     */
    async twoFactorStatus(accessToken: string): Promise<TwoFactorStatusResult> {
        return this.handleResponse<{ enabled: boolean }, TwoFactorStatusResult>(
            httpClient.get("/account/2fa/status", bearer(accessToken)),
            (data) => ({ enabled: data.enabled, kind: "two_factor_status" }),
            "Could not load two-factor status",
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
