/**
 * Browse scenario — pure HTTP against backend API.
 *
 * Featured, facets, a second PLP filtered by brand or categoryId, then PDP
 * for an in-stock product and related items. Empty catalog fails fast.
 */
import { check, fail, sleep } from "k6";
import { apiGet } from "./helpers.js";

/**
 * @param {import("k6/http").RefinedResponse} res
 * @param {string} [field]
 * @returns {*}
 */
function jsonField(res, field) {
    try {
        return field ? res.json(field) : res.json();
    } catch (_) {
        return null;
    }
}

export default function browse() {
    const featured = apiGet("/products/featured");
    check(featured, { "featured 200": (r) => r.status === 200 });
    const featuredList = jsonField(featured) || [];
    check(featured, {
        "featured not empty": () => Array.isArray(featuredList) && featuredList.length > 0,
    });

    sleep(0.5);

    const facets = apiGet("/products/facets");
    check(facets, { "facets 200": (r) => r.status === 200 });

    let filterQuery = "";
    const brands = jsonField(facets, "brands") || [];
    const categories = jsonField(facets, "categories") || [];
    if (brands.length > 0 && brands[0].value) {
        const brand = brands[Math.floor(Math.random() * brands.length)].value;
        filterQuery = `&brand=${encodeURIComponent(brand)}`;
    } else if (categories.length > 0) {
        const catalog = apiGet("/categories");
        check(catalog, { "categories 200": (r) => r.status === 200 });
        const categoryRows = jsonField(catalog) || [];
        const facetName = categories[Math.floor(Math.random() * categories.length)].value;
        const matched = categoryRows.find((row) => row && row.name === facetName);
        if (matched && matched.id != null) {
            filterQuery = `&categoryId=${matched.id}`;
        }
    }

    const plp = apiGet(`/products?page=0&size=20&sort=relevance${filterQuery}`);
    check(plp, { "plp 200": (r) => r.status === 200 });

    const content = jsonField(plp, "content") || [];
    if (!content.length) {
        fail("kataloog puudub, ära seemenda");
    }
    check(plp, { "plp has products": () => content.length > 0 });

    sleep(0.3);

    const inStock = content.filter((item) => item && item.inStock);
    check(plp, { "plp has inStock product": () => inStock.length > 0 });

    if (inStock.length > 0) {
        const productId = inStock[Math.floor(Math.random() * inStock.length)].id;
        const pdp = apiGet(`/products/${productId}`);
        check(pdp, { "pdp 200": (r) => r.status === 200 });

        sleep(0.2);

        const related = apiGet(`/products/${productId}/related`);
        check(related, { "related 200": (r) => r.status === 200 });
    }

    sleep(1);
}
