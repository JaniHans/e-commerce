import {createContext, useContext, useState} from 'react';
// shared context object React uses for lookup
const AuthContext = createContext(null);

// parent wrapper component for AuthContext that owns the actual runtime state
function AuthProvider({children}) {

    const [user, setUser] = useState(null);
    const [loading, setLoading] = useState(false);

    // components are using these methods to set the global state
    const login = (loggedInUser) => {
    setUser(loggedInUser);
    }
    // components are using these methods to set the global state
    const logout = () => {
        setUser(null);

    }


    return (
        <AuthContext value={{ user, loading, login, logout}}>
            {children}
        </AuthContext>
    );
}

export const useAuth = () => {
    if (AuthContext === undefined) {
        throw new Error("Authentication object not used within AuthProvider")
    }
    return useContext(AuthContext);
}

export default AuthProvider;