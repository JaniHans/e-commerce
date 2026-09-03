/**
 * Product summary card linking to the product detail page.
 *
 * Ratings are read-only here: shoppers submit reviews on the product detail page.
 * Adding to the cart stays on the catalog page.
 */
import { Link } from "react-router";
import { useAddToCart } from "../../../cart/useAddToCart.ts";
import type { ProductSummaryResponse } from "../../../product/types.ts";
import { productIdString } from "../../../product/types.ts";
import ProductImage from "./ProductImage.tsx";

type ProductCardProps = {
    product: ProductSummaryResponse;
    /** Grid is the catalog default; list shows the description excerpt beside the image. */
    variant?: "grid" | "list";
};

/**
 * Renders a catalog card for one product summary.
 */
function ProductCard({ product, variant = "grid" }: ProductCardProps) {
    const id = productIdString(product.id);
    const {
        adding,
        errorMessage: cartError,
        buttonLabel,
        addToCart,
    } = useAddToCart();

    const priceLabel = new Intl.NumberFormat("en-US", {
        style: "currency",
        currency: "EUR",
    }).format(product.price);
    const isList = variant === "list";

    return (
        <div
            className={
                isList
                    ? "flex flex-col gap-4 overflow-hidden rounded-md border border-amber-100 bg-white p-4 shadow-sm sm:flex-row sm:items-stretch"
                    : "flex h-full flex-col overflow-hidden rounded-md border border-amber-100 bg-white shadow-sm transition hover:border-amber-200"
            }
        >
            <Link
                to={`/product/${id}`}
                className={
                    isList
                        ? "relative block h-40 w-full shrink-0 overflow-hidden rounded-md bg-amber-50 sm:h-auto sm:w-48"
                        : "group block aspect-square overflow-hidden bg-amber-50"
                }
            >
                <ProductImage
                    imageUrl={product.imageUrl}
                    imageVariants={product.imageVariants}
                    name={product.name}
                    distinctive={product.brand || product.categoryName}
                    sizes="card"
                />
            </Link>

            <div className={isList ? "flex min-w-0 flex-1 flex-col" : "flex flex-1 flex-col"}>
                <div className={isList ? "min-w-0" : "flex flex-1 flex-col gap-1 p-4"}>
                    <p className="text-xs font-semibold uppercase tracking-wide text-amber-700">
                        {product.brand}
                    </p>
                    <Link to={`/product/${id}`} className="text-base font-semibold text-stone-950 hover:text-stone-800">
                        {product.name}
                    </Link>
                    {product.categoryName && (
                        <p className="text-xs text-stone-500">{product.categoryName}</p>
                    )}
                    {isList && product.descriptionExcerpt && (
                        <p className="mt-2 text-sm leading-6 text-stone-600">{product.descriptionExcerpt}</p>
                    )}
                    <div className={isList ? "mt-3 flex flex-wrap items-center gap-3" : "mt-auto flex items-center justify-between pt-3"}>
                        <span className="text-sm font-semibold text-stone-900">{priceLabel}</span>
                        <Link
                            to={`/product/${id}#reviews`}
                            className="text-xs text-stone-500 underline-offset-2 hover:text-amber-800 hover:underline"
                        >
                            {product.ratingAvg.toFixed(1)} ({product.ratingCount} review
                            {product.ratingCount === 1 ? "" : "s"})
                        </Link>
                    </div>
                </div>

                <div className={isList ? "mt-4 sm:mt-auto sm:pt-3" : "px-4 pb-4"}>
                    {cartError && (
                        <p className="mb-2 text-xs text-red-600" role="alert">
                            {cartError}
                        </p>
                    )}
                    <button
                        type="button"
                        disabled={adding || product.inStock === false}
                        onClick={() => void addToCart(id)}
                        className="w-full rounded-md bg-stone-900 px-3 py-2 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700 disabled:opacity-50"
                    >
                        {product.inStock === false ? "Out of stock" : buttonLabel}
                    </button>
                </div>
            </div>
        </div>
    );
}

export default ProductCard;
