import { type ReactNode, useState } from "react";
import type { LoginResponse } from "../auth/types.ts";
import { AuthContext } from "./AuthContext.ts";

interface AuthContextProps {
    children: ReactNode;
}

function AuthProvider({ children }: AuthContextProps) {
    const [authenticatedSession, setAuthenticatedSession] = useState<LoginResponse | null>(null);
    const [isGuest, setIsGuest] = useState<boolean>(false);

    const login = (loggedInUser: LoginResponse) => {
        setIsGuest(false);
        setAuthenticatedSession(loggedInUser);
    };

    const logout = () => {
        setIsGuest(false);
        setAuthenticatedSession(null);
    };

    const continueAsGuest = () => {
        setAuthenticatedSession(null);
        setIsGuest(true);
    };

    return (
        <AuthContext value={{ authenticatedSession, isGuest, login, logout, continueAsGuest }}>
            {children}
        </AuthContext>
    );
}

export default AuthProvider;
