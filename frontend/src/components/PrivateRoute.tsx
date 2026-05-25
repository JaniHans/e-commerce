
import { useAuth} from "../context/AuthProvider.tsx";
import {useNavigate} from "react-router";
import {useState} from "react";


function PrivateRoute(props) {

    const {user} = useAuth();
    const navigate = useNavigate();
    const [isAuthenticated, setAuthenticated] = useState(!!user);



    function reDirectToHomePage() {
        navigate("/")
    }

    return (
        <div>{isAuthenticated ? {props} : reDirectToHomePage()}</div>
    );
}

export default PrivateRoute;