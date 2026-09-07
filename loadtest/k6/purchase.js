/**
 * Purchase scenario — HTTP checkout against the backend API and Stripe sandbox.
 *
 * Register, login, add one in-stock unit, place order, confirm PaymentIntent
 * with pm_card_visa (no PAN), then POST /checkout/{id}/payments/confirm.
 */
import { check } from "k6";
import { Counter } from "k6/metrics";
import {
    addToCart,
    confirmPayment,
    confirmStripePaymentIntent,
    estonianCheckoutBody,
    isInventoryExhausted,
    loginUser,
    paymentIntentIdFromClientSecret,
    pickRandomInStockProduct,
    placeOrder,
    registerUser,
} from "./helpers.js";

const PURCHASE_COMPLETED = new Counter("purchase_completed");
const PURCHASE_ERRORS = new Counter("purchase_errors");
const INVENTORY_EXHAUSTED = new Counter("inventory_exhausted");

const PASSWORD = "LoadTest123!";

/**
 * One paid order, or a measured inventory miss.
 *
 * @returns {boolean|"inventory"}
 */
export default function purchase() {
    const picked = pickRandomInStockProduct();
    if (picked.inventoryExhausted || !picked.product) {
        INVENTORY_EXHAUSTED.add(1);
        check(null, { "purchase inventory available": () => false });
        return "inventory";
    }

    const email = `k6-buyer-${__VU}-${__ITER}-${Date.now()}@example.test`;
    const registered = registerUser(email, PASSWORD);
    if (!check(registered, { "register 201": (r) => r.status === 201 || r.status === 200 })) {
        PURCHASE_ERRORS.add(1);
        return false;
    }

    const loggedIn = loginUser(email, PASSWORD);
    const accessToken = loggedIn.accessToken;
    if (!check(loggedIn, { "login 200 with token": (r) => r.status === 200 && !!r.accessToken })) {
        PURCHASE_ERRORS.add(1);
        return false;
    }

    const cart = addToCart(picked.product.id, 1, accessToken);
    if (isInventoryExhausted(cart)) {
        INVENTORY_EXHAUSTED.add(1);
        check(null, { "purchase inventory available": () => false });
        return "inventory";
    }
    if (!check(cart, { "cart 201": (r) => r.status === 201 })) {
        PURCHASE_ERRORS.add(1);
        return false;
    }

    const order = placeOrder(estonianCheckoutBody(email), accessToken);
    if (isInventoryExhausted(order)) {
        INVENTORY_EXHAUSTED.add(1);
        check(null, { "purchase inventory available": () => false });
        return "inventory";
    }
    if (!check(order, { "checkout 201": (r) => r.status === 201 })) {
        PURCHASE_ERRORS.add(1);
        return false;
    }

    let orderId = null;
    let clientSecret = null;
    try {
        orderId = order.json("id");
        clientSecret = order.json("paymentClientSecret");
    } catch (_) {
        // parse failure
    }
    const paymentIntentId = paymentIntentIdFromClientSecret(clientSecret);
    if (!orderId || !paymentIntentId) {
        check(null, { "checkout returned paymentClientSecret": () => false });
        PURCHASE_ERRORS.add(1);
        return false;
    }

    const stripe = confirmStripePaymentIntent(paymentIntentId);
    if (!check(stripe, { "stripe confirm 200": (r) => r.status === 200 })) {
        PURCHASE_ERRORS.add(1);
        return false;
    }

    const confirmed = confirmPayment(String(orderId), accessToken);
    let status = "";
    let paymentStatus = "";
    try {
        status = confirmed.json("status") || "";
        paymentStatus = confirmed.json("paymentStatus") || "";
    } catch (_) {
        // parse failure
    }
    const paid = confirmed.status === 200 && (status === "paid" || paymentStatus === "succeeded");
    check(confirmed, { "purchase paid": () => paid });

    if (paid) {
        PURCHASE_COMPLETED.add(1);
        return true;
    }
    PURCHASE_ERRORS.add(1);
    return false;
}
