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

export type ErrorResponse = {
    status : boolean;
    code : number;
    message : string;
}

export type AuthResult =  RegisterResponse | ErrorResponse | LoginResponse

