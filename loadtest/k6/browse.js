/**
 * Browse scenario — pure HTTP against backend API.
 *
 * Simulates a shopper browsing: featured products, PLP with facets,
 * product detail page, and related products.
 */
import { check, sleep } from "k6";
import { apiGet } from "./helpers.js";

export default function browse() {
    // Home: featured products
    const featured = apiGet("/products/featured");
    check(featured, { "featured 200": (r) => r.status === 200 });

    sleep(0.5);

    // PLP: facets then filtered product list
    const facets = apiGet("/products/facets");
    check(facets, { "facets 200": (r) => r.status === 200 });

    const plp = apiGet("/products?page=0&size=20&sort=relevance");
    check(plp, { "plp 200": (r) => r.status === 200 });

    sleep(0.3);

    // Pick a product id from the list for PDP
    let productId = null;
    try {
        const content = plp.json("content");
        if (content && content.length > 0) {
            productId = content[Math.floor(Math.random() * content.length)].id;
        }
    } catch (_) {
        // parse failure — skip PDP
    }

    if (productId) {
        const pdp = apiGet(`/products/${productId}`);
        check(pdp, { "pdp 200": (r) => r.status === 200 });

        sleep(0.2);

        const related = apiGet(`/products/${productId}/related`);
        check(related, { "related 200": (r) => r.status === 200 });
    }

    sleep(1);
}
