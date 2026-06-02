import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import './index.css'
import App from "./app/App.tsx";
import {BrowserRouter} from "react-router";
import AuthProvider from "./context/AuthProvider.tsx";



createRoot(document.getElementById('root')!).render(
    <BrowserRouter>
        <StrictMode>
         <AuthProvider>
            <App />
         </AuthProvider>
        </StrictMode>,
        </BrowserRouter>
)
