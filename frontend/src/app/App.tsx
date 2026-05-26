import './App.css'
import {Route, Routes} from "react-router";
import LoginPage from "../pages/LoginPage.tsx";
import RegisterPage from "../pages/RegisterPage.tsx";
import HomePage from "../pages/home/HomePage.tsx";
import CartPage from "../pages/cart/CartPage.tsx";
import MarketSchedule from "../pages/market/MarketSchedule.tsx";
import ProductPage from "../pages/product/ProductPage.tsx";
import DashBoard from "../pages/dashboard/DashBoard.tsx";
import PrivateRoute from "../components/PrivateRoute.tsx";


function App() {


  return (
    <>
        <Routes>
            <Route path="/" element={<HomePage/>}></Route>
            <Route path="/login" element={<LoginPage/>}></Route>
            <Route path="/register" element={<RegisterPage/>}></Route>
            <Route path="/cart" element={<CartPage/>}></Route>
            <Route path="/market" element={<MarketSchedule/>}></Route>
            <Route path="/product" element={<ProductPage/>}></Route>
            <Route path="/dashboard" element={<PrivateRoute><DashBoard/></PrivateRoute>}></Route>
        </Routes>
    </>
  )
}

export default App
