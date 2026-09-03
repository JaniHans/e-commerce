/**
 * Document title and meta-description helpers for SC-19.0 SEO caps.
 *
 * Titles stay under 60 characters with a short brand suffix. Descriptions are
 * clamped to 155–160 characters so search snippets stay in the expected window.
 */

export const TITLE_MAX_LENGTH = 60;
export const DESCRIPTION_MIN_LENGTH = 155;
export const DESCRIPTION_MAX_LENGTH = 160;
export const BRAND_SUFFIX = " | Profumo";

const DESCRIPTION_FILLER = " Naturalmente Amati pours beeswax candles in Italy.";

/**
 * Truncates on the last word boundary that still fits `max` characters.
 *
 * @param text - Raw page or product title
 * @param max - Inclusive character budget
 * @returns Trimmed text that never exceeds `max`
 */
export function truncateOnWordBoundary(text: string, max: number): string {
    const trimmed = text.trim().replace(/\s+/g, " ");
    if (trimmed.length <= max) {
        return trimmed;
    }
    const sliced = trimmed.slice(0, max);
    const lastSpace = sliced.lastIndexOf(" ");
    const minKeep = Math.floor(max * 0.6);
    if (lastSpace >= minKeep) {
        return sliced.slice(0, lastSpace).replace(/[.,;:!?-]+$/u, "").trimEnd();
    }
    return sliced.trimEnd();
}

/**
 * Builds a unique document title under 60 characters.
 *
 * @param pageTitle - Route or entity name without the brand suffix
 * @returns Title plus ` | Profumo`, truncated on a word boundary when needed
 */
export function documentTitle(pageTitle: string): string {
    const budget = TITLE_MAX_LENGTH - BRAND_SUFFIX.length;
    return `${truncateOnWordBoundary(pageTitle, budget)}${BRAND_SUFFIX}`;
}

/**
 * Fits copy into the 155–160 character meta-description window.
 *
 * @param copy - Unique route description
 * @returns Description whose length is between 155 and 160 inclusive
 */
export function metaDescription(copy: string): string {
    let text = truncateOnWordBoundary(copy, DESCRIPTION_MAX_LENGTH);
    if (text.length >= DESCRIPTION_MIN_LENGTH) {
        return text.slice(0, DESCRIPTION_MAX_LENGTH);
    }
    while (text.length < DESCRIPTION_MIN_LENGTH) {
        const remaining = DESCRIPTION_MIN_LENGTH - text.length;
        text += DESCRIPTION_FILLER.slice(0, remaining);
    }
    return text.slice(0, DESCRIPTION_MAX_LENGTH);
}

/**
 * Alt text from the product name plus a distinguishing attribute, never an object key.
 *
 * @param name - Product display name
 * @param distinctive - Brand, category, or similar human-readable attribute
 * @returns Screen-reader label for a product photograph
 */
export function productImageAlt(name: string, distinctive?: string | null): string {
    const label = name.trim();
    const extra = distinctive?.trim() ?? "";
    if (extra.length > 0 && extra.toLowerCase() !== label.toLowerCase()) {
        return `${label}, ${extra}`;
    }
    return label;
}
