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
    /** Human-friendly identifier shown in the navbar greeting (e.g. "Welcome, ..."). */
    displayName?: string;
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
