import { useAuth} from "../context/AuthProvider.tsx";
import {useNavigate} from "react-router";
import type {ReactNode} from "react";

interface ProtectedRoutes {
    children : ReactNode;
}

function PrivateRoute({ children } : ProtectedRoutes) {

    const { authenticatedSession} = useAuth();
    const navigate = useNavigate();

    console.log(authenticatedSession)

    if (!authenticatedSession) {
        navigate("/login")
        return;
    }

    return (
        <div>{children}</div>
    );
}

export default PrivateRoute;