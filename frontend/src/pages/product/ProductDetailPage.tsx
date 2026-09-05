/**
 * Public product detail page with metric and imperial dimensions.
 */
import { useCallback, useEffect, useState } from "react";
import { Link, useLocation, useParams } from "react-router";
import NavBar from "../../components/NavBar.tsx";
import Footer from "../../components/Footer.tsx";
import { useAddToCart } from "../../cart/useAddToCart.ts";
import { productApi } from "../../product/api.ts";
import { isProductError, productIdString, type ProductDetailResponse, type ProductSummaryResponse } from "../../product/types.ts";
import ProductImage from "./components/ProductImage.tsx";
import ProductReviewSection from "./components/ProductReviewSection.tsx";
import ProductCard from "./components/ProductCard.tsx";
import PageMeta from "../../seo/PageMeta.tsx";
import { ROUTE_META } from "../../seo/routeMeta.ts";

/**
 * Renders a single product detail view loaded from GET /api/products/{id}.
 */
function ProductDetailPage() {
    const { productId } = useParams<{ productId: string }>();
    const { hash } = useLocation();
    const { adding, errorMessage: addError, buttonLabel, addToCart } = useAddToCart();

    const [product, setProduct] = useState<ProductDetailResponse | null>(null);
    const [related, setRelated] = useState<ProductSummaryResponse[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);

    useEffect(() => {
        let cancelled = false;

        async function load(): Promise<void> {
            if (!productId) {
                setError("Product not found");
                setLoading(false);
                return;
            }

            setLoading(true);
            setError(null);
            setRelated([]);
            const result = await productApi.getProduct(productId);
            if (cancelled) {
                return;
            }

            if (isProductError(result)) {
                setError(result.message);
                setProduct(null);
                setRelated([]);
            } else {
                setProduct(result);
                const relatedResult = await productApi.getRelated(productId);
                if (!cancelled && !isProductError(relatedResult)) {
                    setRelated(relatedResult);
                }
            }
            setLoading(false);
        }

        void load();
        return () => {
            cancelled = true;
        };
    }, [productId]);

    const productLoaded = product !== null;

    // Client-side navigation from a catalog card lands here before #reviews exists, so the
    // browser cannot honour the fragment on its own.
    useEffect(() => {
        if (!productLoaded || hash !== "#reviews") {
            return;
        }
        document.getElementById("reviews")?.scrollIntoView({ behavior: "smooth", block: "start" });
    }, [productLoaded, hash]);

    /**
     * Re-reads the product after the shopper rates it, so the header aggregate matches the
     * server. Deliberately skips the loading state: flipping it would unmount the review
     * section and throw away its list, sort, and comment draft.
     */
    const refreshProduct = useCallback(async (): Promise<void> => {
        if (!productId) {
            return;
        }
        const result = await productApi.getProduct(productId);
        if (!isProductError(result)) {
            setProduct(result);
        }
    }, [productId]);

    const outOfStock = product != null && product.stockQuantity === 0;
    const priceLabel = product
        ? new Intl.NumberFormat("en-US", { style: "currency", currency: "EUR" }).format(product.price)
        : "";

    return (
        <div className="min-h-screen bg-stone-50 text-stone-900">
            <PageMeta
                title={product?.name ?? ROUTE_META.productFallback.title}
                description={
                    product
                        ? `${product.name} by ${product.brand}. ${product.description}`
                        : ROUTE_META.productFallback.description
                }
            />
            <NavBar />
            <main className="mx-auto max-w-7xl px-4 py-10 sm:px-6 lg:px-8">
                <Link
                    to="/product"
                    className="text-sm font-semibold text-amber-800 underline-offset-2 hover:underline"
                >
                    ← Back to products
                </Link>

                {loading && (
                    <p className="mt-10 text-sm text-stone-600">Loading product…</p>
                )}

                {error && (
                    <div className="mt-10 rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
                        {error}
                    </div>
                )}

                {product && (
                    <>
                    <section className="mt-8 grid gap-10 lg:grid-cols-[1fr_1fr] lg:items-start">
                        <div className="overflow-hidden rounded-md border border-amber-100 bg-white shadow-sm">
                            <div className="aspect-square">
                                <ProductImage
                                    imageUrl={product.imageUrl}
                                    imageVariants={product.imageVariants}
                                    name={product.name}
                                    distinctive={product.brand || product.categoryName}
                                    sizes="full"
                                />
                            </div>
                        </div>

                        <div>
                            <p className="text-sm font-semibold uppercase tracking-[0.14em] text-amber-700">
                                {product.brand}
                            </p>
                            <h1 className="mt-2 text-3xl font-semibold text-stone-950 sm:text-4xl">
                                {product.name}
                            </h1>
                            {product.categoryName && (
                                <p className="mt-2 text-sm text-stone-500">{product.categoryName}</p>
                            )}

                            <div className="mt-4 flex flex-wrap items-center gap-4">
                                <span className="text-2xl font-semibold text-stone-950">{priceLabel}</span>
                                <a
                                    href="#reviews"
                                    className="text-sm text-stone-600 underline-offset-2 hover:text-amber-800 hover:underline"
                                >
                                    {product.ratingAvg.toFixed(1)} · {product.ratingCount} review
                                    {product.ratingCount === 1 ? "" : "s"}
                                </a>
                            </div>

                            <p className="mt-6 text-base leading-7 text-stone-700">{product.description}</p>

                            <dl className="mt-8 grid gap-3 rounded-md border border-amber-100 bg-white p-5 text-sm shadow-sm sm:grid-cols-2">
                                <div>
                                    <dt className="font-semibold text-stone-800">Stock</dt>
                                    <dd className="mt-1 text-stone-600">{product.stockQuantity}</dd>
                                </div>
                                <div>
                                    <dt className="font-semibold text-stone-800">Brand</dt>
                                    <dd className="mt-1 text-stone-600">{product.brand}</dd>
                                </div>
                                {product.dimensions?.metric && (
                                    <div className="sm:col-span-2">
                                        <dt className="font-semibold text-stone-800">Dimensions (metric)</dt>
                                        <dd className="mt-1 text-stone-600">
                                            {formatMetric(product.dimensions.metric)}
                                        </dd>
                                    </div>
                                )}
                                {product.dimensions?.imperial && (
                                    <div className="sm:col-span-2">
                                        <dt className="font-semibold text-stone-800">Dimensions (imperial)</dt>
                                        <dd className="mt-1 text-stone-600">
                                            {formatImperial(product.dimensions.imperial)}
                                        </dd>
                                    </div>
                                )}
                            </dl>

                            {addError && (
                                <div className="mt-4 rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
                                    {addError}
                                </div>
                            )}

                            <div className="mt-8 flex flex-wrap gap-3">
                                <button
                                    type="button"
                                    data-testid="add-to-cart"
                                    disabled={adding || outOfStock}
                                    onClick={() => {
                                        if (product) {
                                            void addToCart(String(product.id));
                                        }
                                    }}
                                    className="rounded-md bg-stone-900 px-5 py-3 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700 disabled:opacity-50"
                                >
                                    {outOfStock ? "Out of stock" : buttonLabel}
                                </button>
                                <Link
                                    to="/product"
                                    className="rounded-md border border-amber-200 bg-white px-5 py-3 text-sm font-semibold text-stone-800 transition hover:bg-amber-50"
                                >
                                    Continue browsing
                                </Link>
                            </div>
                        </div>
                    </section>

                    <ProductReviewSection
                        productId={productIdString(product.id)}
                        ratingAvg={product.ratingAvg}
                        ratingCount={product.ratingCount}
                        onReviewCreated={() => void refreshProduct()}
                    />

                    {related.length > 0 && (
                        <section className="mt-12">
                            <h2 className="text-xl font-semibold text-stone-950">Related products</h2>
                            <div className="mt-4 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
                                {related.map((item) => (
                                    <ProductCard
                                        key={productIdString(item.id)}
                                        product={item}
                                        variant="grid"
                                    />
                                ))}
                            </div>
                        </section>
                    )}
                    </>
                )}
            </main>
            <Footer />
        </div>
    );
}

function formatMetric(metric: {
    weightGrams?: number | null;
    lengthMm?: number | null;
    widthMm?: number | null;
    heightMm?: number | null;
}): string {
    const parts: string[] = [];
    if (metric.weightGrams != null) parts.push(`${metric.weightGrams} g`);
    if (metric.lengthMm != null || metric.widthMm != null || metric.heightMm != null) {
        parts.push(
            `${metric.lengthMm ?? "—"} × ${metric.widthMm ?? "—"} × ${metric.heightMm ?? "—"} mm`,
        );
    }
    return parts.join(" · ") || "—";
}

function formatImperial(imperial: {
    weightOz?: number | null;
    lengthIn?: number | null;
    widthIn?: number | null;
    heightIn?: number | null;
}): string {
    const parts: string[] = [];
    if (imperial.weightOz != null) parts.push(`${imperial.weightOz} oz`);
    if (imperial.lengthIn != null || imperial.widthIn != null || imperial.heightIn != null) {
        parts.push(
            `${imperial.lengthIn ?? "—"} × ${imperial.widthIn ?? "—"} × ${imperial.heightIn ?? "—"} in`,
        );
    }
    return parts.join(" · ") || "—";
}

export default ProductDetailPage;
