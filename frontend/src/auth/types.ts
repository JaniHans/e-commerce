export type LoginRequest = {
    userNameOrEmail: string;
    password: string;
}

export type RegisterRequest = {
    email: string;
    password: string;
}

export type LoginResponse = | {
    id : string;
    accessToken : string;
    tokenType : string;
    expiresIn : bigint;
    success : boolean;
    message : string;
    kind : "login"
}


export type RegisterResponse= | {
    id : string;
    email: string;
    createdAt? : string;
    message : string;
    success : boolean;
    kind : "register"
    authority: string;
}

export type AuthResponse = {
    accessToken : string;
    tokenType : string;
    expiresIn : bigint;
    message : string;
}

export type ProblemDetail = {
    title? : string;
    detail: string;
}

export type ErrorResponse = {
    success: boolean;
    title: string;
    code : number;
    message : string;
    kind : "error"
}

export type NetworkErrorResponse = {
    success: boolean;
    title: string;
    code : number;
    message : string;
    kind : "error"
}

export type AuthResult = | RegisterResponse | ErrorResponse | LoginResponse | NetworkErrorResponse;

