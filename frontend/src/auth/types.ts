export type LoginRequest = {
    userNameOrEmail: string;
    password: string;
};

export type RegisterRequest = {
    email: string;
    password: string;
};


export type LoginResponse = {
    id: string;
    accessToken: string;
    tokenType: string;
    expiresIn: bigint;
    success: boolean;
    message: string;
    kind: "login";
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

export type AuthResult = RegisterResponse | LoginResponse ;

