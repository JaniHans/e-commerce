import './App.css'
import {Route, Routes} from "react-router";
import LoginPage from "../pages/LoginPage.tsx";
import RegisterPage from "../pages/RegisterPage.tsx";
import CartPage from "../pages/cart/CartPage.tsx";
import CheckoutPage from "../pages/checkout/CheckoutPage.tsx";
import CheckoutConfirmationPage from "../pages/checkout/CheckoutConfirmationPage.tsx";
import MarketSchedule from "../pages/market/MarketSchedule.tsx";
import ProductCatalogPage from "../pages/product/ProductCatalogPage.tsx";
import ProductDetailPage from "../pages/product/ProductDetailPage.tsx";
import AdminProductListPage from "../pages/admin/products/AdminProductListPage.tsx";
import AdminProductCreatePage from "../pages/admin/products/AdminProductCreatePage.tsx";
import AdminProductEditPage from "../pages/admin/products/AdminProductEditPage.tsx";
import DashBoard from "../pages/dashboard/DashBoard.tsx";
import AdminPage from "../pages/admin/AdminPage.tsx";
import PrivateRoute from "../components/PrivateRoute.tsx";
import RootRoute from "../components/RootRoute.tsx";
import OAuthCallbackPage from "../pages/OAuthCallbackPage.tsx";
import ForgotPasswordPage from "../pages/ForgotPasswordPage.tsx";
import ResetPasswordPage from "../pages/ResetPasswordPage.tsx";
import TwoFactorVerifyPage from "../pages/TwoFactorVerifyPage.tsx";
import TwoFactorSetupPage from "../pages/TwoFactorSetupPage.tsx";
import AccountSecurityPage from "../pages/AccountSecurityPage.tsx";
import OrdersPage from "../pages/account/OrdersPage.tsx";
import OrderDetailPage from "../pages/account/OrderDetailPage.tsx";
import ProfilePage from "../pages/account/ProfilePage.tsx";
import AdminProfilePage from "../pages/account/AdminProfilePage.tsx";
import AdminOrdersPage from "../pages/admin/orders/AdminOrdersPage.tsx";
import AdminOrderDetailPage from "../pages/admin/orders/AdminOrderDetailPage.tsx";
import AdminUsersPage from "../pages/admin/users/AdminUsersPage.tsx";
import AdminUserDetailPage from "../pages/admin/users/AdminUserDetailPage.tsx";
import ContactPage from "../pages/ContactPage.tsx";
import About from "../components/About.tsx";
import NotFoundPage from "../pages/NotFoundPage.tsx";

const ADMIN_AUTHORITY = "ADMIN";

function App() {

  return (
    <>
        <Routes>
            {/* Root shows the login page when signed out, the home page otherwise. */}
            <Route path="/" element={<RootRoute/>}></Route>
            <Route path="/login" element={<LoginPage/>}></Route>
            <Route path="/register" element={<RegisterPage/>}></Route>
            <Route path="/forgot-password" element={<ForgotPasswordPage/>}></Route>
            <Route path="/reset-password" element={<ResetPasswordPage/>}></Route>
            {/* Backend OAuth success redirects here after setting the refresh cookie. */}
            <Route path="/oauth/callback" element={<OAuthCallbackPage/>}></Route>
            {/* Second-factor verification: reached from password login (router state) or OAuth (query param). */}
            <Route path="/2fa/verify" element={<TwoFactorVerifyPage/>}></Route>
            <Route path="/2fa/setup" element={<PrivateRoute><TwoFactorSetupPage/></PrivateRoute>}></Route>
            <Route path="/account/security" element={<PrivateRoute><AccountSecurityPage/></PrivateRoute>}></Route>
            <Route path="/account/orders" element={<PrivateRoute><OrdersPage/></PrivateRoute>}></Route>
            <Route path="/account/orders/:orderId" element={<PrivateRoute><OrderDetailPage/></PrivateRoute>}></Route>
            <Route path="/account/profile" element={<PrivateRoute><ProfilePage/></PrivateRoute>}></Route>
            <Route path="/account/admin-profile" element={<PrivateRoute><AdminProfilePage/></PrivateRoute>}></Route>
            <Route path="/cart" element={<CartPage/>}></Route>
            <Route path="/checkout" element={<CheckoutPage/>}></Route>
            <Route path="/checkout/confirmation" element={<CheckoutConfirmationPage/>}></Route>
            <Route path="/market" element={<MarketSchedule/>}></Route>
            <Route path="/product" element={<ProductCatalogPage/>}></Route>
            <Route path="/search" element={<ProductCatalogPage/>}></Route>
            <Route path="/product/:productId" element={<ProductDetailPage/>}></Route>
            <Route path="/my-account" element={<PrivateRoute><DashBoard/></PrivateRoute>}></Route>
            <Route
                path="/admin"
                element={
                    <PrivateRoute requiredAuthority={ADMIN_AUTHORITY}>
                        <AdminPage/>
                    </PrivateRoute>
                }
            ></Route>
            <Route
                path="/admin/orders"
                element={
                    <PrivateRoute requiredAuthority={ADMIN_AUTHORITY}>
                        <AdminOrdersPage/>
                    </PrivateRoute>
                }
            ></Route>
            <Route
                path="/admin/orders/:orderId"
                element={
                    <PrivateRoute requiredAuthority={ADMIN_AUTHORITY}>
                        <AdminOrderDetailPage/>
                    </PrivateRoute>
                }
            ></Route>
            <Route
                path="/admin/products"
                element={
                    <PrivateRoute requiredAuthority={ADMIN_AUTHORITY}>
                        <AdminProductListPage/>
                    </PrivateRoute>
                }
            ></Route>
            <Route
                path="/admin/products/new"
                element={
                    <PrivateRoute requiredAuthority={ADMIN_AUTHORITY}>
                        <AdminProductCreatePage/>
                    </PrivateRoute>
                }
            ></Route>
            <Route
                path="/admin/products/:productId/edit"
                element={
                    <PrivateRoute requiredAuthority={ADMIN_AUTHORITY}>
                        <AdminProductEditPage/>
                    </PrivateRoute>
                }
            ></Route>
            <Route
                path="/admin/users"
                element={
                    <PrivateRoute requiredAuthority={ADMIN_AUTHORITY}>
                        <AdminUsersPage/>
                    </PrivateRoute>
                }
            ></Route>
            <Route
                path="/admin/users/:userId"
                element={
                    <PrivateRoute requiredAuthority={ADMIN_AUTHORITY}>
                        <AdminUserDetailPage/>
                    </PrivateRoute>
                }
            ></Route>
            <Route path="/contact" element={<ContactPage/>}></Route>
            <Route path="/about" element={<About/>}></Route>
            <Route path="*" element={<NotFoundPage/>}></Route>
        </Routes>
    </>
  )
}

export default App
