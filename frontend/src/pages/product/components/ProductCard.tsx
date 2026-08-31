/**
 * Product summary card linking to the product detail page.
 *
 * Includes an interactive 1–5 star control under the image and an Add to cart
 * button below the price. Guests are sent to login for ratings; authenticated
 * users POST to `/api/reviews`, which only accepts products they have bought.
 * The card is told up front whether the viewer is eligible so it can disable the
 * stars with a reason instead of failing after the click.
 * Comments are not written here: the badge beside the stars leads to the product
 * page, where the full review list and the comment form live.
 * Adding to the cart stays on the catalog page.
 */
import { useEffect, useState } from "react";
import { Link } from "react-router";
import { useAddToCart } from "../../../cart/useAddToCart.ts";
import type { ProductSummaryResponse } from "../../../product/types.ts";
import { productIdString } from "../../../product/types.ts";
import { eligibilityHint } from "../../../review/messages.ts";
import type { ReviewEligibility } from "../../../review/types.ts";
import { useSubmitRating } from "../../../review/useSubmitRating.ts";
import ProductImage from "./ProductImage.tsx";
import ProductStarRating from "./ProductStarRating.tsx";

type ProductCardProps = {
    product: ProductSummaryResponse;
    /** Undefined while the answer is loading, or for anonymous visitors. */
    reviewEligibility?: ReviewEligibility;
};

/**
 * Renders a catalog card for one product summary.
 */
function ProductCard({ product, reviewEligibility }: ProductCardProps) {
    const id = productIdString(product.id);
    const {
        adding,
        errorMessage: cartError,
        buttonLabel,
        addToCart,
    } = useAddToCart();
    const { submitting, errorMessage, clearError, submitRating } = useSubmitRating(id);

    const [ratingAvg, setRatingAvg] = useState(product.ratingAvg);
    const [ratingCount, setRatingCount] = useState(product.ratingCount);
    const [selectedRating, setSelectedRating] = useState(0);

    useEffect(() => {
        setRatingAvg(product.ratingAvg);
        setRatingCount(product.ratingCount);
        setSelectedRating(0);
        clearError();
    }, [product.id, product.ratingAvg, product.ratingCount, clearError]);

    const priceLabel = new Intl.NumberFormat("en-US", {
        style: "currency",
        currency: "EUR",
    }).format(product.price);

    const ratingBlocked = reviewEligibility !== undefined && !reviewEligibility.canReview;
    const blockedHint = ratingBlocked ? eligibilityHint(reviewEligibility.reason) : null;

    /**
     * Submits a star rating and folds it into the displayed aggregate on success.
     */
    async function handleRate(rating: number): Promise<void> {
        const created = await submitRating(rating);
        if (!created) {
            return;
        }

        setSelectedRating(rating);
        setRatingAvg((previousAvg) =>
            Number((((previousAvg * ratingCount) + rating) / (ratingCount + 1)).toFixed(1)),
        );
        setRatingCount((previousCount) => previousCount + 1);
    }

    return (
        <div className="flex h-full flex-col overflow-hidden rounded-md border border-amber-100 bg-white shadow-sm transition hover:border-amber-200 hover:shadow-md">
            <Link to={`/product/${id}`} className="group block aspect-square overflow-hidden bg-amber-50">
                <ProductImage imageUrl={product.imageUrl} name={product.name} />
            </Link>

            <div className="border-b border-amber-50 px-4 py-2">
                <div className="flex items-center justify-between gap-2">
                    <div
                        onClick={(event) => {
                            event.preventDefault();
                            event.stopPropagation();
                        }}
                    >
                        <ProductStarRating
                            value={selectedRating}
                            disabled={submitting || selectedRating > 0 || ratingBlocked}
                            onRate={(rating) => void handleRate(rating)}
                        />
                    </div>

                    <Link
                        to={`/product/${id}#reviews`}
                        aria-label={`Read ${ratingCount} review${ratingCount === 1 ? "" : "s"} for ${product.name}`}
                        className="inline-flex items-center gap-1 rounded-md px-1.5 py-1 text-xs font-semibold text-stone-600 transition hover:bg-amber-50 hover:text-amber-800"
                    >
                        <svg
                            aria-hidden="true"
                            viewBox="0 0 24 24"
                            fill="none"
                            stroke="currentColor"
                            strokeWidth="1.8"
                            strokeLinecap="round"
                            strokeLinejoin="round"
                            className="h-4 w-4"
                        >
                            <path d="M21 11.5a8.38 8.38 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.38 8.38 0 0 1-3.8-.9L3 21l1.9-5.7a8.38 8.38 0 0 1-.9-3.8 8.5 8.5 0 0 1 4.7-7.6 8.38 8.38 0 0 1 3.8-.9h.5a8.48 8.48 0 0 1 8 8v.5Z" />
                        </svg>
                        {ratingCount}
                    </Link>
                </div>

                {blockedHint && !errorMessage && (
                    <p className="mt-1 text-xs text-stone-500">{blockedHint}</p>
                )}
                {errorMessage && (
                    <p className="mt-1 text-xs text-red-600" role="alert">
                        {errorMessage}
                    </p>
                )}
            </div>

            <Link to={`/product/${id}`} className="group flex flex-1 flex-col gap-1 p-4">
                <p className="text-xs font-semibold uppercase tracking-wide text-amber-700">
                    {product.brand}
                </p>
                <h2 className="text-base font-semibold text-stone-950 group-hover:text-stone-800">
                    {product.name}
                </h2>
                {product.categoryName && (
                    <p className="text-xs text-stone-500">{product.categoryName}</p>
                )}
                <div className="mt-auto flex items-center justify-between pt-3">
                    <span className="text-sm font-semibold text-stone-900">{priceLabel}</span>
                    <span className="text-xs text-stone-500">
                        {ratingAvg.toFixed(1)} ({ratingCount})
                    </span>
                </div>
            </Link>

            <div
                className="px-4 pb-4"
                onClick={(event) => {
                    event.preventDefault();
                    event.stopPropagation();
                }}
            >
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
    );
}

export default ProductCard;
