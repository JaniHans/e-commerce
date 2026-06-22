import { useContext } from "react";
import { AuthContext } from "./AuthContext.ts";

export const useAuth = () => {
    const context = useContext(AuthContext);

    if (context === null) {
        throw new Error("Authentication object not used within AuthProvider");
    }
    return context;
};
