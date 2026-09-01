/**
 * Storefront home page with a live featured grid and category collections.
 */
import { useEffect, useState } from "react";
import { Link } from "react-router";
import NavBar from "../../components/NavBar.tsx";
import Footer from "../../components/Footer.tsx";
import { productApi } from "../../product/api.ts";
import {
    isProductError,
    type CategoryResponse,
    type ProductSummaryResponse,
} from "../../product/types.ts";
import MarketSchedule from "../market/MarketSchedule.tsx";
import ProductPreview from "../product/components/ProductPreview.tsx";

/**
 * Renders the home page, loading featured products and collections from the catalog APIs.
 */
function HomePage() {
    const [featured, setFeatured] = useState<ProductSummaryResponse[]>([]);
    const [categories, setCategories] = useState<CategoryResponse[]>([]);
    const [error, setError] = useState<string | null>(null);

    useEffect(() => {
        let cancelled = false;

        async function loadHome(): Promise<void> {
            const [featuredResult, categoryResult] = await Promise.all([
                productApi.getFeatured(),
                productApi.listCategories(),
            ]);
            if (cancelled) {
                return;
            }

            const messages: string[] = [];
            if (isProductError(featuredResult)) {
                messages.push(featuredResult.message);
                setFeatured([]);
            } else {
                setFeatured(featuredResult);
            }
            if (isProductError(categoryResult)) {
                messages.push(categoryResult.message);
                setCategories([]);
            } else {
                setCategories(categoryResult);
            }
            setError(messages.length > 0 ? messages.join(" ") : null);
        }

        void loadHome();
        return () => {
            cancelled = true;
        };
    }, []);

    return (
        <div className="min-h-screen bg-[#fffaf0] text-stone-900">
            <NavBar/>
            <main>
                <section className="bg-[#fffaf0] px-4 py-16 sm:px-6 lg:px-8">
                    <div className="mx-auto max-w-7xl">
                        <p className="text-sm font-semibold uppercase text-amber-700">Naturalmente amati</p>
                        <h1 className="mt-5 max-w-3xl text-4xl font-semibold text-stone-950 sm:text-6xl">
                            Bee wax candles for warm, quiet rooms.
                        </h1>
                        <p className="mt-6 max-w-2xl text-lg leading-8 text-stone-700">
                            Profumo sells soft natural candles with a warm white and honey-toned visual system, keeping the storefront simple, readable, and calm.
                        </p>
                        <div className="mt-8 flex flex-wrap gap-3">
                            <Link to="/product" className="rounded-md bg-stone-900 px-5 py-3 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700">
                                Shop candles
                            </Link>
                            <Link to="/market" className="rounded-md border border-amber-200 bg-white px-5 py-3 text-sm font-semibold text-stone-800 transition hover:bg-amber-50">
                                Market schedule
                            </Link>
                        </div>
                    </div>
                </section>
                {error && (
                    <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
                        <div className="rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800" role="alert">
                            {error}
                        </div>
                    </div>
                )}
                {categories.length > 0 && (
                    <section className="bg-[#fffaf0] px-4 pb-8 sm:px-6 lg:px-8">
                        <div className="mx-auto max-w-7xl">
                            <h2 className="text-2xl font-semibold text-stone-950">Collections</h2>
                            <ul className="mt-4 flex flex-wrap gap-3">
                                {categories.map((category) => (
                                    <li key={category.id}>
                                        <Link
                                            to={`/product?categoryId=${category.id}`}
                                            className="inline-flex rounded-md border border-amber-200 bg-white px-4 py-2 text-sm font-semibold text-stone-800 transition hover:bg-amber-50"
                                        >
                                            {category.name}
                                        </Link>
                                    </li>
                                ))}
                            </ul>
                        </div>
                    </section>
                )}
                <ProductPreview products={featured} />
                <MarketSchedule/>
            </main>
            <Footer/>
        </div>
    );
}

export default HomePage;
