/**
 * Shared product image rendering. Always loads a real photograph URL when one
 * exists; derived -thumb/-card keys are fallbacks only, never the first request.
 */
import { useEffect, useState, type SyntheticEvent } from "react";
import { productImageAlt } from "../../../seo/documentTitle.ts";

export type ProductImageUsage = "thumb" | "card" | "full";

type ProductImageProps = {
    imageUrl: string | null | undefined;
    imageVariants?: Record<string, string> | null;
    name: string;
    /** Brand or category; combined with `name` for alt text, never an object key. */
    distinctive?: string | null;
    className?: string;
    /** Kept for callers; the original URL is always preferred over srcset thumbs. */
    sizes?: ProductImageUsage | string;
};

const VARIANT_ORDER = ["full", "card", "thumb"] as const;

/**
 * Unique photograph URLs, original first so a missing `-thumb` object cannot win.
 *
 * @param imageUrl - Public URL of the stored original
 * @param variants - Named variant URLs from the API
 * @returns Ordered unique URLs
 */
export function productImageCandidates(
    imageUrl: string | null | undefined,
    variants?: Record<string, string> | null,
): string[] {
    const seen = new Set<string>();
    const candidates: string[] = [];
    const push = (url: string | null | undefined): void => {
        const trimmed = url?.trim();
        if (!trimmed || seen.has(trimmed)) {
            return;
        }
        seen.add(trimmed);
        candidates.push(trimmed);
    };
    push(imageUrl);
    if (variants) {
        for (const name of VARIANT_ORDER) {
            push(variants[name]);
        }
        for (const url of Object.values(variants)) {
            push(url);
        }
    }
    return candidates;
}

/**
 * Picks the first loadable product image URL.
 *
 * @param imageUrl - Public URL of the stored original
 * @param variants - Named variant URLs from the API
 * @returns First non-empty URL, or undefined
 */
export function resolveProductImageSrc(
    imageUrl: string | null | undefined,
    variants?: Record<string, string> | null,
): string | undefined {
    return productImageCandidates(imageUrl, variants)[0];
}

/**
 * Renders a product photograph. Placeholder only when no URL exists.
 */
function ProductImage({
    imageUrl,
    imageVariants,
    name,
    distinctive,
    className = "",
}: ProductImageProps) {
    const [src, setSrc] = useState(() => resolveProductImageSrc(imageUrl, imageVariants));
    const alt = productImageAlt(name, distinctive);

    useEffect(() => {
        setSrc(resolveProductImageSrc(imageUrl, imageVariants));
    }, [imageUrl, imageVariants]);

    function handleError(event: SyntheticEvent<HTMLImageElement>): void {
        const failed = event.currentTarget.currentSrc || event.currentTarget.src;
        const remaining = productImageCandidates(imageUrl, imageVariants).filter((url) => url !== failed);
        setSrc(remaining[0]);
    }

    if (src) {
        return (
            <img
                src={src}
                alt={alt}
                className={`h-full w-full object-cover ${className}`}
                onError={handleError}
            />
        );
    }

    return (
        <div
            className={`flex h-full w-full items-center justify-center bg-[radial-gradient(circle_at_50%_30%,#fff3c4_0,#f0c261_34%,#c08a3e_62%,#5d3d24_100%)] ${className}`}
            role="img"
            aria-label={alt}
        />
    );
}

export default ProductImage;
