import { type ReactNode, useState } from "react";
import type { LoginResponse } from "../auth/types.ts";
import { AuthContext } from "./AuthContext.ts";

interface AuthContextProps {
    children: ReactNode;
}

function AuthProvider({ children }: AuthContextProps) {
    const [authenticatedSession, setAuthenticatedSession] = useState<LoginResponse | null>(null);

    const login = (loggedInUser: LoginResponse) => {
        setAuthenticatedSession(loggedInUser);
    };

    const logout = () => {
        setAuthenticatedSession(null);
    };

    return (
        <AuthContext value={{ authenticatedSession, login, logout }}>
            {children}
        </AuthContext>
    );
}

export default AuthProvider;
