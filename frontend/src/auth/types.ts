export type LoginRequest = {
    userNameOrEmail: string;
    password: string;
}

export type RegisterRequest = {
    userNameOrEmail: string;
    password: string;
}

export type LoginResponse = | {
    success : true;
    token : string;
    } | {
    success: false;
    errorMessage: string;
}


export type RegisterResponse= | {
    success: true;
    token: string;
    } | {
    success: false;
    errorMessage: string;
}

export type reqisterRequestFunction = (request: RegisterRequest) => Promise<RegisterResponse>;
export type loginRequestFunction = (request : LoginRequest) => Promise<LoginResponse>;
