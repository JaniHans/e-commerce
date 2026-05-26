import {createContext, type ReactNode, useContext, useState} from 'react';
import type {LoginResponse} from "../auth/types.ts";

interface AuthContextType {
    user: LoginResponse | null;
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

    const [user, setUser] = useState<LoginResponse | null>(null);


    // components are using these methods to set the global state
    const login = (loggedInUser: LoginResponse) => {
    setUser(loggedInUser);
    }
    // components are using these methods to set the global state
    const logout = () => {
        setUser(null);
    }
    return (
        <AuthContext value={{ user, login, logout}}>
            {children}
        </AuthContext>
    );
}

export const useAuth = () => {
    if (AuthContext === null) {
        throw new Error("Authentication object not used within AuthProvider")
    }
    return useContext(AuthContext);
}

export default AuthProvider;