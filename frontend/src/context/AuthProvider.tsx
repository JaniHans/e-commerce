import {createContext, type ReactNode, useContext, useState} from 'react';
import type {LoginResponse} from "../auth/types.ts";

interface AuthContextType {
    authenticatedSession: LoginResponse | null;
    login : (user: LoginResponse) => void;
    logout : () => void;
}

interface AuthContextProps {
    children : ReactNode;
}

// shared context object React uses for lookup
const AuthContext = createContext<AuthContextType | null>(null);

// parent wrapper component for AuthContext that owns the actual runtime state
function AuthProvider({children} : AuthContextProps) {

    const [authenticatedSession, setAuthenticatedSession] = useState<LoginResponse | null>(null);

    // components are using these methods to set the global state
    const login = (loggedInUser: LoginResponse) => {
        setAuthenticatedSession(loggedInUser);

    }
    // components are using these methods to set the global state
    const logout = () => {
        setAuthenticatedSession(null);
    }
    return (
        <AuthContext value={{ authenticatedSession, login, logout}}>
            {children}
        </AuthContext>
    );
}

export const useAuth = () => {
    const context = useContext(AuthContext);

    if (context === null) {
        throw new Error("Authentication object not used within AuthProvider")
    }
    return context;
}

export default AuthProvider;