/**
 * Entry gate for the root ("/") path.
 *
 * The storefront opens on the login page for first-time / signed-out visitors,
 * while authenticated users and visitors who chose "continue as a guest" see
 * the home page at the same URL. This lets the home link stay "/" and always
 * resolve to the correct screen based on the current session state.
 */
import { useAuth } from "../context/useAuth.ts";
import HomePage from "../pages/home/HomePage.tsx";
import LoginPage from "../pages/LoginPage.tsx";

/**
 * Renders the login page when anonymous, otherwise the home page.
 *
 * @returns The login page for signed-out visitors, or the home page for
 * authenticated users and guests.
 */
function RootRoute() {
    const { authenticatedSession, isGuest } = useAuth();

    if (!authenticatedSession && !isGuest) {
        return <LoginPage />;
    }

    return <HomePage />;
}

export default RootRoute;
