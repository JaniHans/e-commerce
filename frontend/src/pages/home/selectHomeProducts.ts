/**
 * Picks distinct catalog products for the home page hero and preview visuals.
 */
import type { ProductSummaryResponse } from "../../product/types.ts";

export type HomeProducts = readonly [
    ProductSummaryResponse | undefined,
    ProductSummaryResponse | undefined,
];

/**
 * Returns a shuffled copy of the given items.
 *
 * @param items - Source items to shuffle
 * @returns A new array in random order
 */
function shuffle<T>(items: readonly T[]): T[] {
    const copy = [...items];
    for (let i = copy.length - 1; i > 0; i -= 1) {
        const j = Math.floor(Math.random() * (i + 1));
        const left = copy[i];
        const right = copy[j];
        if (left === undefined || right === undefined) {
            continue;
        }
        copy[i] = right;
        copy[j] = left;
    }
    return copy;
}

/**
 * Selects up to two distinct products, preferring rows that have an image.
 *
 * Call once after a successful list fetch, not on every render.
 *
 * @param products - Catalog summaries from GET /api/products
 * @returns Hero product first, preview product second; missing slots are undefined
 */
export function selectHomeProducts(products: readonly ProductSummaryResponse[]): HomeProducts {
    const withImages = products.filter((product) => Boolean(product.imageUrl));
    const withoutImages = products.filter((product) => !product.imageUrl);
    const preferred = [...shuffle(withImages), ...shuffle(withoutImages)];
    return [preferred[0], preferred[1]];
}
