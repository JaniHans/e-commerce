/**
 * Home page featured product grid.
 */
import { productIdString, type ProductSummaryResponse } from "../../../product/types.ts";
import ProductCard from "./ProductCard.tsx";

type ProductPreviewProps = {
    /** Featured catalog products from GET /api/products/featured. */
    products: readonly ProductSummaryResponse[];
};

/**
 * Renders the featured products section. An empty list keeps the heading so a
 * failed fetch still has a named region after the error banner.
 */
function ProductPreview({ products }: ProductPreviewProps) {
    return (
        <section className="bg-[#eef2ea] px-4 py-16 sm:px-6 lg:px-8">
            <div className="mx-auto max-w-7xl">
                <p className="text-sm font-semibold uppercase text-amber-700">Featured</p>
                <h2 className="mt-2 text-3xl font-semibold text-stone-950 sm:text-4xl">
                    Candles our shoppers rate highest.
                </h2>
                {products.length === 0 ? (
                    <p className="mt-6 text-sm text-stone-600">
                        Featured products will appear here when the catalog has in-stock items.
                    </p>
                ) : (
                    <div className="mt-8 grid gap-5 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-5">
                        {products.map((product) => (
                            <ProductCard
                                key={productIdString(product.id)}
                                product={product}
                                variant="grid"
                            />
                        ))}
                    </div>
                )}
            </div>
        </section>
    );
}

export default ProductPreview;
