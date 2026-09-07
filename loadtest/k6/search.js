/**
 * Search scenario — pure HTTP against backend API.
 *
 * Typeahead prefixes and result pages use words that appear in the CSV catalog
 * (candles-bulk / decorations-bulk). No invented brand names.
 */
import { check, sleep } from "k6";
import { apiGet } from "./helpers.js";

const SEARCH_TERMS = ["bubble", "bosco", "vetro", "peonia", "snow", "ginger"];

export default function search() {
    const term = SEARCH_TERMS[Math.floor(Math.random() * SEARCH_TERMS.length)];

    for (let i = 1; i <= Math.min(term.length, 5); i++) {
        const partial = term.substring(0, i);
        const suggest = apiGet(`/products/suggestions?q=${encodeURIComponent(partial)}`);
        check(suggest, { "suggestions 200": (r) => r.status === 200 });
        sleep(0.15);
    }

    const results = apiGet(`/products?q=${encodeURIComponent(term)}&sort=relevance&page=0&size=20`);
    check(results, { "search results 200": (r) => r.status === 200 });

    sleep(0.3);

    const facets = apiGet(`/products/facets?q=${encodeURIComponent(term)}`);
    check(facets, { "search facets 200": (r) => r.status === 200 });

    const sortedByPrice = apiGet(`/products?q=${encodeURIComponent(term)}&sort=price_asc&page=0&size=20`);
    check(sortedByPrice, { "sorted results 200": (r) => r.status === 200 });

    sleep(1);
}
