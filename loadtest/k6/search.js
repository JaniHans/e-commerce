/**
 * Search scenario — pure HTTP against backend API.
 *
 * Simulates typeahead suggestions followed by a filtered, sorted result page.
 */
import { check, sleep } from "k6";
import { apiGet } from "./helpers.js";

const SEARCH_TERMS = ["candle", "bubble", "bosco", "vetro", "snow", "ginger", "decoration", "peonia"];

export default function search() {
    const term = SEARCH_TERMS[Math.floor(Math.random() * SEARCH_TERMS.length)];

    // Typeahead: suggestions endpoint (fired on every keystroke in the UI)
    for (let i = 1; i <= Math.min(term.length, 5); i++) {
        const partial = term.substring(0, i);
        const suggest = apiGet(`/products/suggestions?q=${encodeURIComponent(partial)}`);
        check(suggest, { "suggestions 200": (r) => r.status === 200 });
        sleep(0.15);
    }

    // Full search result page
    const results = apiGet(`/products?q=${encodeURIComponent(term)}&sort=relevance&page=0&size=20`);
    check(results, { "search results 200": (r) => r.status === 200 });

    sleep(0.3);

    // Facets for the same query
    const facets = apiGet(`/products/facets?q=${encodeURIComponent(term)}`);
    check(facets, { "search facets 200": (r) => r.status === 200 });

    // Sort variation
    const sortedByPrice = apiGet(`/products?q=${encodeURIComponent(term)}&sort=price_asc&page=0&size=20`);
    check(sortedByPrice, { "sorted results 200": (r) => r.status === 200 });

    sleep(1);
}
