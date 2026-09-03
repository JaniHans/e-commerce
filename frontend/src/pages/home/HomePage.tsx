/**
 * Storefront home page with a lifestyle carousel, featured grid, and collections.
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
import PageMeta from "../../seo/PageMeta.tsx";
import { ROUTE_META } from "../../seo/routeMeta.ts";
import HomeCarousel from "./HomeCarousel.tsx";

/**
 * Renders the home page: lifestyle carousel, featured products, and collections.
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
        <div className="min-h-screen bg-stone-50 text-stone-900">
            <PageMeta title={ROUTE_META.home.title} description={ROUTE_META.home.description} />
            <NavBar/>
            <main>
                <section className="bg-stone-50 px-4 py-8 sm:px-6 sm:py-10 lg:px-8">
                    <div className="mx-auto max-w-7xl">
                        <h1 className="sr-only">Profumo beeswax candles</h1>
                        <div className="mx-auto max-w-5xl">
                            <HomeCarousel />
                            <div className="mt-8 flex flex-wrap items-center justify-center gap-3">
                                <Link to="/product" className="rounded-md bg-stone-900 px-5 py-3 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700">
                                    Shop candles
                                </Link>
                                <Link to="/market" className="rounded-md border border-amber-200 bg-white px-5 py-3 text-sm font-semibold text-stone-800 transition hover:bg-amber-50">
                                    Market schedule
                                </Link>
                            </div>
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
                    <section className="bg-[#eef2ea] px-4 pb-8 sm:px-6 lg:px-8">
                        <div className="mx-auto max-w-7xl text-center">
                            <h2 className="text-2xl font-semibold text-stone-950">Collections</h2>
                            <ul className="mt-4 flex flex-wrap items-center justify-center gap-3">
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
                <MarketSchedule embedded/>
            </main>
            <Footer/>
        </div>
    );
}

export default HomePage;
