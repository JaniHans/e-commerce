/**
 * Shared product image rendering with null-safe placeholder and optional srcset.
 */
import { productImageAlt } from "../../../seo/documentTitle.ts";

export type ProductImageUsage = "thumb" | "card" | "full";

type ProductImageProps = {
    imageUrl: string | null | undefined;
    imageVariants?: Record<string, string> | null;
    name: string;
    /** Brand or category; combined with `name` for alt text, never an object key. */
    distinctive?: string | null;
    className?: string;
    /** Layout hint for `sizes`, or a raw sizes string. */
    sizes?: ProductImageUsage | string;
};

const USAGE_SIZES: Record<ProductImageUsage, string> = {
    thumb: "96px",
    card: "(min-width: 1280px) 20vw, (min-width: 1024px) 33vw, (min-width: 640px) 50vw, 100vw",
    full: "(min-width: 1024px) 50vw, 100vw",
};

const VARIANT_WIDTHS: Record<string, number> = {
    thumb: 160,
    card: 480,
    full: 1440,
};

/**
 * Builds a `srcset` from named variant URLs when at least one is present.
 */
function srcSetFromVariants(variants: Record<string, string> | null | undefined): string | undefined {
    if (!variants) {
        return undefined;
    }
    const parts: string[] = [];
    for (const [name, url] of Object.entries(variants)) {
        if (!url) {
            continue;
        }
        const width = VARIANT_WIDTHS[name];
        parts.push(width ? `${url} ${String(width)}w` : url);
    }
    return parts.length > 0 ? parts.join(", ") : undefined;
}

function sizesValue(sizes: ProductImageUsage | string | undefined): string | undefined {
    if (!sizes) {
        return USAGE_SIZES.card;
    }
    if (sizes === "thumb" || sizes === "card" || sizes === "full") {
        return USAGE_SIZES[sizes];
    }
    return sizes;
}

/**
 * Renders a product image or a honey-tone placeholder when imageUrl is missing.
 */
function ProductImage({
    imageUrl,
    imageVariants,
    name,
    distinctive,
    className = "",
    sizes = "card",
}: ProductImageProps) {
    const alt = productImageAlt(name, distinctive);
    if (imageUrl) {
        const srcSet = srcSetFromVariants(imageVariants);
        return (
            <img
                src={imageUrl}
                srcSet={srcSet}
                sizes={srcSet ? sizesValue(sizes) : undefined}
                alt={alt}
                className={`h-full w-full object-cover ${className}`}
            />
        );
    }

    return (
        <div
            className={`flex h-full w-full items-center justify-center bg-[radial-gradient(circle_at_50%_30%,#fff3c4_0,#f0c261_34%,#c08a3e_62%,#5d3d24_100%)] ${className}`}
            role="img"
            aria-label={alt}
        >
            <span className="px-4 text-center text-sm font-semibold text-white/90">{name}</span>
        </div>
    );
}

export default ProductImage;
