import {useAuth} from "../../context/AuthProvider.tsx";


function DashBoard() {

    const { authenticatedSession } = useAuth();
    console.log(authenticatedSession)


    // load userdata and render it somewhere
    // have products page inside the component


    return (
        <div>You are finally on dashboard page</div>
    );
}

export default DashBoard;