import axios, { type AxiosInstance, type AxiosRequestConfig } from "axios";

export const apiBaseUrl = import.meta.env.VITE_API_URL
    ? String(import.meta.env.VITE_API_URL)
    : "http://localhost:8080/api";

const DEFAULT_TIMEOUT_MS = 10_000;

type HttpClientOptions = Omit<AxiosRequestConfig, "baseURL" | "withCredentials"> & {
    baseURL?: string;
    includeCredentials?: boolean;
};

export function createHttpClient(options: HttpClientOptions = {}): AxiosInstance {
    const {
        includeCredentials = false,
        headers,
        ...axiosConfig
    } = options;

    return axios.create({
        baseURL: apiBaseUrl,
        timeout: DEFAULT_TIMEOUT_MS,
        withCredentials: includeCredentials,
        ...axiosConfig,
        headers: {
            Accept: "application/json",
            "Content-Type": "application/json",
            ...headers,
        },
    });
}

export const httpClient = createHttpClient();

export const httpClientWithCredentials = createHttpClient({
    includeCredentials: true,
});

export default httpClient;
