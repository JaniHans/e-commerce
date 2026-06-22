import { createContext } from "react";
import type { LoginResponse } from "../auth/types.ts";

/**
 * Shared authentication state and actions exposed through {@link AuthContext}.
 */
export interface AuthContextType {
    /** Current authenticated session, or `null` when no user is logged in. */
    authenticatedSession: LoginResponse | null;
    /** `true` when the visitor chose to browse the storefront without logging in. */
    isGuest: boolean;
    /** Stores the authenticated session and clears any guest state. */
    login: (user: LoginResponse) => void;
    /** Clears the authenticated session and any guest state. */
    logout: () => void;
    /** Marks the visitor as a guest so they can browse read-only pages. */
    continueAsGuest: () => void;
}

export const AuthContext = createContext<AuthContextType | null>(null);
