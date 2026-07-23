/**
 * Product summary card linking to the product detail page.
 */
import { Link } from "react-router";
import type { ProductSummaryResponse } from "../../../product/types.ts";
import { productIdString } from "../../../product/types.ts";
import ProductImage from "./ProductImage.tsx";

type ProductCardProps = {
    product: ProductSummaryResponse;
};

/**
 * Renders a catalog card for one product summary.
 */
function ProductCard({ product }: ProductCardProps) {
    const id = productIdString(product.id);
    const priceLabel = new Intl.NumberFormat("en-US", {
        style: "currency",
        currency: "EUR",
    }).format(product.price);

    return (
        <Link
            to={`/product/${id}`}
            className="group flex h-full flex-col overflow-hidden rounded-md border border-amber-100 bg-white shadow-sm transition hover:border-amber-200 hover:shadow-md"
        >
            <div className="aspect-square overflow-hidden bg-amber-50">
                <ProductImage imageUrl={product.imageUrl} name={product.name} />
            </div>
            <div className="flex flex-1 flex-col gap-1 p-4">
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
                        {product.ratingAvg.toFixed(1)} ({product.ratingCount})
                    </span>
                </div>
            </div>
        </Link>
    );
}

export default ProductCard;
