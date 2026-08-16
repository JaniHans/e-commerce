/**
 * Product summary card linking to the product detail page.
 *
 * Includes an interactive 1–5 star control under the image and an Add to cart
 * button below the price. Guests are sent to login for ratings; authenticated
 * users POST to `/api/reviews`. Duplicate ratings surface as a conflict.
 * Adding to the cart stays on the catalog page.
 */
import { useEffect, useState } from "react";
import { Link, useNavigate } from "react-router";
import { useAddToCart } from "../../../cart/useAddToCart.ts";
import { useAuth } from "../../../context/useAuth.ts";
import type { ProductSummaryResponse } from "../../../product/types.ts";
import { productIdString } from "../../../product/types.ts";
import { reviewApi } from "../../../review/api.ts";
import ProductImage from "./ProductImage.tsx";
import ProductStarRating from "./ProductStarRating.tsx";

type ProductCardProps = {
    product: ProductSummaryResponse;
};

/**
 * Renders a catalog card for one product summary.
 */
function ProductCard({ product }: ProductCardProps) {
    const id = productIdString(product.id);
    const navigate = useNavigate();
    const { authenticatedSession } = useAuth();
    const {
        adding,
        errorMessage: cartError,
        buttonLabel,
        addToCart,
    } = useAddToCart();

    const [ratingAvg, setRatingAvg] = useState(product.ratingAvg);
    const [ratingCount, setRatingCount] = useState(product.ratingCount);
    const [selectedRating, setSelectedRating] = useState(0);
    const [submitting, setSubmitting] = useState(false);
    const [errorMessage, setErrorMessage] = useState<string | null>(null);

    useEffect(() => {
        setRatingAvg(product.ratingAvg);
        setRatingCount(product.ratingCount);
        setSelectedRating(0);
        setErrorMessage(null);
    }, [product.id, product.ratingAvg, product.ratingCount]);

    const priceLabel = new Intl.NumberFormat("en-US", {
        style: "currency",
        currency: "EUR",
    }).format(product.price);

    /**
     * Submits a star rating, or redirects unauthenticated visitors to login.
     */
    async function handleRate(rating: number) {
        setErrorMessage(null);

        const accessToken = authenticatedSession?.accessToken;
        if (!accessToken) {
            navigate("/login");
            return;
        }

        setSubmitting(true);
        const result = await reviewApi.createReview(accessToken, {
            productId: id,
            rating,
            comment: "",
        });
        setSubmitting(false);

        if ("kind" in result && result.kind === "error") {
            setErrorMessage(result.message);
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

            <div
                className="border-b border-amber-50 px-4 py-2"
                onClick={(event) => {
                    event.preventDefault();
                    event.stopPropagation();
                }}
            >
                <ProductStarRating
                    value={selectedRating}
                    disabled={submitting || selectedRating > 0}
                    onRate={handleRate}
                />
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
