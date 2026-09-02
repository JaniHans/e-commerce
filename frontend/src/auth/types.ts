export type LoginRequest = {
    userNameOrEmail: string;
    password: string;
    captchaToken?: string;
};

export type RegisterRequest = {
    email: string;
    password: string;
    captchaToken?: string;
};


export type LoginResponse = {
    id: string;
    accessToken: string;
    tokenType: string;
    expiresIn: number;
    status?: boolean;
    success?: boolean;
    message: string;
    kind: "login";
    authority?: string;
    /** Profile first name shown in Welcome. Never an email address. */
    displayName?: string;
    /**
     * When true the caller is an ADMIN who still must enrol TOTP. The access token
     * is enrolment-scoped; `/api/admin/**` stays blocked until enrolment completes.
     */
    adminTwoFactorEnrollmentRequired?: boolean;
};

/**
 * Raw shape returned by `/auth/login` and `/auth/2fa/verify` before it is mapped into a
 * discriminated-union result. When `twoFactorRequired` is `true` the token fields are
 * empty and `challengeId` carries the pending-login correlator instead.
 */
export type LoginApiResponse = {
    id: string;
    accessToken: string;
    tokenType: string;
    expiresIn: number;
    status?: boolean;
    message: string;
    authority?: string;
    twoFactorRequired?: boolean;
    challengeId?: string | null;
    /** True when an ADMIN logged in without an enabled TOTP credential. */
    adminTwoFactorEnrollmentRequired?: boolean;
    /** Profile first name for Welcome. Null when unset. Never an email. */
    firstName?: string | null;
};

/**
 * Signals that the password (or OAuth) first factor succeeded but a second factor is still
 * required. The {@link AuthProvider} must NOT be populated while this is pending.
 */
export type TwoFactorRequiredResponse = {
    kind: "two_factor_required";
    /** Single-use, short-lived correlator passed to `/auth/2fa/verify`. */
    challengeId: string;
    /** Seconds until the challenge expires. */
    expiresIn: number;
};

/** Second-step verification payload submitting the challenge and a TOTP or recovery code. */
export type TwoFactorVerifyRequest = {
    challengeId: string;
    code: string;
};

/** Provisioning data returned when a user starts TOTP enrollment. */
export type TwoFactorSetupResponse = {
    secret: string;
    otpauthUri: string;
    issuer: string;
    kind: "two_factor_setup";
};

/** Request body confirming TOTP enrollment with a first valid code. */
export type TwoFactorConfirmRequest = {
    code: string;
};

/** One-time disclosure of freshly generated recovery codes. */
export type RecoveryCodesResponse = {
    recoveryCodes: readonly string[];
    kind: "recovery_codes";
};

/** Whether the current user has an enabled second factor. */
export type TwoFactorStatusResponse = {
    enabled: boolean;
    kind: "two_factor_status";
};

export type RegisterResponse = {
    id: string;
    email: string;
    createdAt?: string;
    message: string;
    success: boolean;
    kind: "register";
    authority: string;
};




export type ErrorResponse = {
    success: false;
    title: string;
    code: number;
    message: string;
    kind: "error";
    errors?: Record<string, string>;
    /** RFC 9457 ProblemDetail `code` (e.g. INSUFFICIENT_FUNDS), not the HTTP status. */
    problemCode?: string;
};

export type NetworkErrorResponse = {
    success: false;
    title: string;
    code: number;
    message: string;
    kind: "error";
};

export type LogoutResponse = {
    success: true;
    kind: "logout";
};

export type AuthResponse = {
    accessToken: string;
    tokenType: string;
    expiresIn: number;
    message: string;
    /** Profile first name for Welcome. Null when unset. Never an email. */
    firstName?: string | null;
};

export type ForgotPasswordRequest = {
    email: string;
    captchaToken?: string;
};

export type ForgotPasswordResponse = {
    message: string;
    success: true;
    kind: "forgot-password";
};

export type ResetPasswordRequest = {
    token: string;
    newPassword: string;
};

export type ResetPasswordResponse = {
    message: string;
    success: true;
    kind: "reset-password";
};

export type PasswordRecoveryResult = ForgotPasswordResponse | ResetPasswordResponse | ErrorResponse;

export type AuthResult = RegisterResponse | LoginResponse | ErrorResponse;

/** Result of a login attempt: a full session, a pending 2FA challenge, or an error. */
export type LoginResult = LoginResponse | TwoFactorRequiredResponse | ErrorResponse;

/** Result of submitting the second factor: a full session on success, otherwise an error. */
export type TwoFactorVerifyResult = LoginResponse | ErrorResponse;

/** Result of starting TOTP enrollment. */
export type TwoFactorSetupResult = TwoFactorSetupResponse | ErrorResponse;

/** Result of confirming TOTP enrollment (recovery codes shown once). */
export type TwoFactorConfirmResult = RecoveryCodesResponse | ErrorResponse;

/** Result of querying the current 2FA status. */
export type TwoFactorStatusResult = TwoFactorStatusResponse | ErrorResponse;
