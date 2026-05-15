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
}


export type RegisterResponse= | {
    id : string;
    email: string;
    createdAt? : string;
    created : boolean;
    message : string;

}

export type AuthResponse = {
    accessToken : string;
    tokenType : string;
    expiresIn : bigint;
    message : string;
}

export type reqisterRequestFunction = (request: RegisterRequest) => Promise<RegisterResponse>;
export type loginRequestFunction = (request : LoginRequest) => Promise<LoginResponse>;
