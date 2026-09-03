/**
 * Shared helpers for k6 load-test scenarios.
 */
import http from "k6/http";

const BASE_URL = __ENV.BASE_URL || "http://backend:8080/api";

/**
 * JSON GET against the backend API.
 *
 * @param {string} path - API path without leading /api (e.g. "/products/featured")
 * @param {object} [params] - extra k6 http params (headers, tags, etc.)
 * @returns {import("k6/http").RefinedResponse}
 */
export function apiGet(path, params) {
    return http.get(`${BASE_URL}${path}`, Object.assign({ tags: { api: path } }, params || {}));
}

/**
 * JSON POST against the backend API.
 *
 * @param {string} path
 * @param {object|string} body
 * @param {object} [params]
 * @returns {import("k6/http").RefinedResponse}
 */
export function apiPost(path, body, params) {
    const payload = typeof body === "string" ? body : JSON.stringify(body);
    return http.post(
        `${BASE_URL}${path}`,
        payload,
        Object.assign({ headers: { "Content-Type": "application/json" }, tags: { api: path } }, params || {}),
    );
}

/**
 * Registers a fresh user and returns { email, accessToken }.
 * Caller is responsible for uniqueness (append VU id + iteration).
 *
 * @param {string} email
 * @param {string} password
 * @returns {{ email: string, accessToken: string|null }}
 */
export function registerUser(email, password) {
    const res = apiPost("/auth/register", { email, password, captchaToken: "" });
    return { email, accessToken: null, status: res.status };
}

/**
 * Logs in and returns { accessToken, refreshCookie }.
 *
 * @param {string} email
 * @param {string} password
 * @returns {{ accessToken: string|null }}
 */
export function loginUser(email, password) {
    const res = apiPost("/auth/login", { userNameOrEmail: email, password });
    let accessToken = null;
    if (res.status === 200) {
        try {
            accessToken = res.json("accessToken");
        } catch (_) {
            // parse failure
        }
    }
    return { accessToken, status: res.status };
}

/**
 * Adds a product to the cart.
 *
 * @param {string} productId
 * @param {number} quantity
 * @param {string|null} accessToken
 * @returns {import("k6/http").RefinedResponse}
 */
export function addToCart(productId, quantity, accessToken) {
    const headers = { "Content-Type": "application/json" };
    if (accessToken) {
        headers["Authorization"] = `Bearer ${accessToken}`;
    }
    return http.post(
        `${BASE_URL}/cart/items`,
        JSON.stringify({ productId: String(productId), quantity }),
        { headers, tags: { api: "/cart/items" } },
    );
}

/**
 * Fetches the checkout session.
 *
 * @param {string|null} accessToken
 * @returns {import("k6/http").RefinedResponse}
 */
export function getCheckoutSession(accessToken) {
    const headers = {};
    if (accessToken) {
        headers["Authorization"] = `Bearer ${accessToken}`;
    }
    return http.get(`${BASE_URL}/checkout`, { headers, tags: { api: "/checkout" } });
}

/**
 * Places a checkout order (POST /api/checkout).
 *
 * @param {object} body - CheckoutRequest
 * @param {string|null} accessToken
 * @returns {import("k6/http").RefinedResponse}
 */
export function placeOrder(body, accessToken) {
    const headers = { "Content-Type": "application/json" };
    if (accessToken) {
        headers["Authorization"] = `Bearer ${accessToken}`;
    }
    return http.post(`${BASE_URL}/checkout`, JSON.stringify(body), {
        headers,
        tags: { api: "/checkout" },
    });
}

/**
 * Confirms payment (POST /api/checkout/{orderId}/payments/confirm).
 *
 * @param {string} orderId
 * @param {string|null} accessToken
 * @returns {import("k6/http").RefinedResponse}
 */
export function confirmPayment(orderId, accessToken) {
    const headers = { "Content-Type": "application/json" };
    if (accessToken) {
        headers["Authorization"] = `Bearer ${accessToken}`;
    }
    return http.post(`${BASE_URL}/checkout/${orderId}/payments/confirm`, "{}", {
        headers,
        tags: { api: "/checkout/confirm" },
    });
}

export { BASE_URL };
