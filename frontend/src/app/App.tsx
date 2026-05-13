import './App.css'
import {Route, Routes} from "react-router";
import LoginPage from "../pages/LoginPage.tsx";
import RegisterPage from "../pages/RegisterPage.tsx";
import HomePage from "../pages/HomePage.tsx";

function App() {


  return (
    <>
        <Routes>
            <Route path="/" element={<HomePage/>}></Route>
            <Route path="/login" element={<LoginPage/>}></Route>
            <Route path="/register" element={<RegisterPage/>}></Route>
        </Routes>
    </>
  )
}

export default App
