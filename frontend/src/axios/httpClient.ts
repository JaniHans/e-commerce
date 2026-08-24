/**
 * Shared Axios client for the storefront API.
 *
 * Sends cookies (guest cart, refresh). On 401, tries one refresh and retries
 * the original request with the new access token.
 */
import axios, { type InternalAxiosRequestConfig } from "axios";
import { getAccessTokenRefresh } from "../auth/accessTokenRefresh.ts";

export const apiBaseUrl = import.meta.env.VITE_API_URL
    ? String(import.meta.env.VITE_API_URL)
    : "http://localhost:8080/api";

export const httpClient = axios.create({
    baseURL : apiBaseUrl,
    headers: {
        "Content-type" : "application/json"
    },
    withCredentials: true
});

type RetryConfig = InternalAxiosRequestConfig & { _retry?: boolean };

httpClient.interceptors.response.use(
    (response) => response,
    async (error: unknown) => {
        if (!axios.isAxiosError(error) || error.response?.status !== 401) {
            return Promise.reject(error);
        }
        const original = error.config as RetryConfig | undefined;
        if (!original || original._retry) {
            return Promise.reject(error);
        }
        const url = String(original.url ?? "");
        if (url.includes("/auth/refresh") || url.includes("/auth/login") || url.includes("/auth/register")) {
            return Promise.reject(error);
        }
        const refresh = getAccessTokenRefresh();
        if (!refresh) {
            return Promise.reject(error);
        }
        original._retry = true;
        const token = await refresh();
        if (!token) {
            return Promise.reject(error);
        }
        original.headers = original.headers ?? {};
        original.headers.Authorization = `Bearer ${token}`;
        return httpClient.request(original);
    },
);
