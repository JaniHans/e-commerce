import { createContext } from "react";
import type { LoginResponse } from "../auth/types.ts";

export interface AuthContextType {
    authenticatedSession: LoginResponse | null;
    login: (user: LoginResponse) => void;
    logout: () => void;
}

export const AuthContext = createContext<AuthContextType | null>(null);
