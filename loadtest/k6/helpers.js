/**
 * Shared helpers for k6 load-test scenarios.
 *
 * Cookie jar is per-VU: cart_guest from POST /cart/items is reused on checkout.
 * Stripe secret stays in __ENV and is never logged.
 */
import http from "k6/http";
import { fail } from "k6";

const BASE_URL = __ENV.BASE_URL || "http://backend:8080/api";

const INVENTORY_STATUSES = [409];

/**
 * Merges k6 request params so headers and tags from both sides are kept.
 *
 * @param {object} base
 * @param {object} [extra]
 * @returns {object}
 */
function mergeParams(base, extra) {
    const overlay = extra || {};
    return Object.assign({}, base, overlay, {
        headers: Object.assign({}, base.headers || {}, overlay.headers || {}),
        tags: Object.assign({}, base.tags || {}, overlay.tags || {}),
    });
}

/**
 * Authorization header for a logged-in shopper. Cookie jar still sends cart_guest.
 *
 * @param {string|null|undefined} accessToken
 * @returns {object}
 */
export function authHeaders(accessToken) {
    const headers = { "Content-Type": "application/json" };
    if (accessToken) {
        headers["Authorization"] = `Bearer ${accessToken}`;
    }
    return headers;
}

/**
 * JSON GET against the backend API.
 *
 * @param {string} path - API path without leading /api (e.g. "/products/featured")
 * @param {object} [params] - extra k6 http params (headers, tags, etc.)
 * @returns {import("k6/http").RefinedResponse}
 */
export function apiGet(path, params) {
    return http.get(
        `${BASE_URL}${path}`,
        mergeParams({ tags: { api: path } }, params),
    );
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
        mergeParams(
            { headers: { "Content-Type": "application/json" }, tags: { api: path } },
            params,
        ),
    );
}

/**
 * True when the API rejected the write because stock ran out (measured bottleneck).
 *
 * @param {import("k6/http").RefinedResponse} res
 * @returns {boolean}
 */
export function isInventoryExhausted(res) {
    return res != null && INVENTORY_STATUSES.indexOf(res.status) !== -1;
}

/**
 * Treat 200/201 and stock-409 as expected so inventory exhaustion is not http_req_failed.
 *
 * @returns {Function}
 */
export function expectedOkOrInventory() {
    return http.expectedStatuses(200, 201, 409);
}

/**
 * Registers a fresh user and returns { email, accessToken }.
 * Caller is responsible for uniqueness (append VU id + iteration).
 *
 * @param {string} email
 * @param {string} password
 * @returns {{ email: string, accessToken: string|null, status: number }}
 */
export function registerUser(email, password) {
    const res = apiPost("/auth/register", { email, password, captchaToken: "" });
    return { email, accessToken: null, status: res.status };
}

/**
 * Logs in and returns { accessToken }.
 *
 * @param {string} email
 * @param {string} password
 * @returns {{ accessToken: string|null, status: number }}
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
 * Adds a product to the cart. JWT plus the VU cookie jar (cart_guest).
 *
 * @param {string} productId
 * @param {number} quantity
 * @param {string|null} accessToken
 * @returns {import("k6/http").RefinedResponse}
 */
export function addToCart(productId, quantity, accessToken) {
    return http.post(
        `${BASE_URL}/cart/items`,
        JSON.stringify({ productId: String(productId), quantity }),
        {
            headers: authHeaders(accessToken),
            tags: { api: "/cart/items" },
            responseCallback: expectedOkOrInventory(),
        },
    );
}

/**
 * Fetches the checkout session.
 *
 * @param {string|null} accessToken
 * @returns {import("k6/http").RefinedResponse}
 */
export function getCheckoutSession(accessToken) {
    return http.get(`${BASE_URL}/checkout`, {
        headers: authHeaders(accessToken),
        tags: { api: "/checkout" },
    });
}

/**
 * Places a checkout order (POST /api/checkout).
 *
 * @param {object} body - CheckoutRequest
 * @param {string|null} accessToken
 * @returns {import("k6/http").RefinedResponse}
 */
export function placeOrder(body, accessToken) {
    return http.post(`${BASE_URL}/checkout`, JSON.stringify(body), {
        headers: authHeaders(accessToken),
        tags: { api: "/checkout" },
        responseCallback: expectedOkOrInventory(),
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
    return http.post(`${BASE_URL}/checkout/${orderId}/payments/confirm`, "{}", {
        headers: authHeaders(accessToken),
        tags: { api: "/checkout/confirm" },
    });
}

/**
 * PaymentIntent id from Stripe.js-style client secret (`pi_..._secret_...`).
 *
 * @param {string|null|undefined} clientSecret
 * @returns {string|null}
 */
export function paymentIntentIdFromClientSecret(clientSecret) {
    if (!clientSecret || typeof clientSecret !== "string") {
        return null;
    }
    const marker = "_secret_";
    const index = clientSecret.indexOf(marker);
    if (index <= 0) {
        return null;
    }
    return clientSecret.substring(0, index);
}

/**
 * Confirms a PaymentIntent in Stripe sandbox with pm_card_visa. No PAN.
 *
 * @param {string} paymentIntentId
 * @returns {import("k6/http").RefinedResponse}
 */
export function confirmStripePaymentIntent(paymentIntentId) {
    const secret = __ENV.STRIPE_SECRET_KEY;
    if (!secret) {
        fail("STRIPE_SECRET_KEY puudub; anna see hosti .env kaudu loadtest overlay'st");
    }
    return http.post(
        `https://api.stripe.com/v1/payment_intents/${encodeURIComponent(paymentIntentId)}/confirm`,
        { payment_method: "pm_card_visa" },
        {
            headers: {
                Authorization: `Bearer ${secret}`,
                "Content-Type": "application/x-www-form-urlencoded",
            },
            tags: { api: "stripe_confirm" },
        },
    );
}

/**
 * Estonia checkout body matching CheckoutRequest.
 *
 * @param {string} email
 * @returns {object}
 */
export function estonianCheckoutBody(email) {
    return {
        email,
        firstName: "Load",
        lastName: "Tester",
        phone: "+37255512345",
        shippingAddress: {
            street: "Test Street 1",
            city: "Tallinn",
            state: "Harjumaa",
            postalCode: "10111",
            country: "EE",
        },
        shippingMethod: "standard",
        paymentMethod: "card",
    };
}

/**
 * First catalog page; fail-fast when the shop has no products (do not seed).
 *
 * @returns {{ product: object|null, inventoryExhausted: boolean }}
 */
export function pickRandomInStockProduct() {
    const res = apiGet("/products?page=0&size=20");
    if (res.status !== 200) {
        fail(`kataloogi päring ebaõnnestus (HTTP ${res.status}), ära seemenda`);
    }
    let content = [];
    try {
        content = res.json("content") || [];
    } catch (_) {
        content = [];
    }
    if (!content.length) {
        fail("kataloog puudub, ära seemenda");
    }
    const inStock = content.filter((item) => item && item.inStock);
    if (!inStock.length) {
        return { product: null, inventoryExhausted: true };
    }
    return {
        product: inStock[Math.floor(Math.random() * inStock.length)],
        inventoryExhausted: false,
    };
}

export { BASE_URL };
