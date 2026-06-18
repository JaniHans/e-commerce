/**
 * Route guard for authenticated-only (and optionally role-restricted) pages.
 *
 * Renders its children only when a session exists and, when an authority is
 * required, when the session authority matches. Unauthenticated visitors are
 * redirected to the login page; authenticated visitors lacking the required
 * authority are sent back to the home page. Redirects use react-router's
 * declarative <Navigate> so they happen safely during render instead of as a
 * side effect.
 */
import type { ReactNode } from "react";
import { Navigate } from "react-router";
import { useAuth } from "../context/useAuth.ts";

/**
 * Props for {@link PrivateRoute}.
 */
interface PrivateRouteProps {
    /** Protected content rendered once access checks pass. */
    children: ReactNode;
    /** Authority the session must hold to view the content (e.g. "ADMIN"). */
    requiredAuthority?: string;
}

/**
 * Restricts access to authenticated users, optionally enforcing an authority.
 *
 * @param props - The protected children and optional required authority.
 * @returns The protected children, or a redirect element when access is denied.
 */
function PrivateRoute({ children, requiredAuthority }: PrivateRouteProps) {
    const { authenticatedSession } = useAuth();

    if (!authenticatedSession) {
        return <Navigate to="/login" replace />;
    }

    if (requiredAuthority && authenticatedSession.authority !== requiredAuthority) {
        return <Navigate to="/" replace />;
    }

    return <>{children}</>;
}

export default PrivateRoute;
