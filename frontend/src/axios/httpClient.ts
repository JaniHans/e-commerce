import axios from "axios";

export const apiBaseUrl = import.meta.env.VITE_API_URL
    ? String(import.meta.env.VITE_API_URL)
    : "http://localhost:8080/api";

export const httpClient = axios.create({
    baseURL : apiBaseUrl,
    headers: {
        "Content-type" : "application/json"
    },
    withCredentials: true
})
