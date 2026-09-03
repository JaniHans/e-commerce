/**
 * Catch-all 404 with a catalog search box and links back to the storefront.
 */
import { useState, type FormEvent } from "react";
import { Link, useNavigate } from "react-router";
import NavBar from "../components/NavBar.tsx";
import Footer from "../components/Footer.tsx";
import PageMeta from "../seo/PageMeta.tsx";
import { ROUTE_META } from "../seo/routeMeta.ts";

/**
 * Renders a not-found page that is not a dead end.
 */
function NotFoundPage() {
    const navigate = useNavigate();
    const [query, setQuery] = useState("");

    function handleSearch(event: FormEvent<HTMLFormElement>): void {
        event.preventDefault();
        const q = query.trim();
        navigate(q ? `/search?q=${encodeURIComponent(q)}` : "/search");
    }

    return (
        <div className="min-h-screen bg-stone-50 text-stone-900">
            <PageMeta title={ROUTE_META.notFound.title} description={ROUTE_META.notFound.description} />
            <NavBar />
            <main className="mx-auto max-w-xl px-4 py-16 sm:px-6 lg:px-8">
                <p className="text-sm font-semibold uppercase tracking-[0.18em] text-amber-700">404</p>
                <h1 className="mt-2 text-3xl font-semibold text-stone-950">This page is not here</h1>
                <p className="mt-3 text-sm leading-6 text-stone-600">
                    The address does not match a shop page. Search the catalog or go back to products or home.
                </p>
                <form role="search" onSubmit={handleSearch} className="mt-8">
                    <label htmlFor="not-found-search" className="sr-only">
                        Search products
                    </label>
                    <div className="flex gap-2">
                        <input
                            id="not-found-search"
                            type="search"
                            value={query}
                            onChange={(event) => setQuery(event.target.value)}
                            placeholder="Search candles"
                            className="w-full rounded-full border border-amber-200 bg-white px-4 py-2 text-sm text-stone-800 outline-none placeholder:text-stone-400 focus:ring-2 focus:ring-amber-500"
                        />
                        <button
                            type="submit"
                            className="rounded-full bg-stone-900 px-4 py-2 text-sm font-semibold text-white transition hover:bg-stone-700"
                        >
                            Search
                        </button>
                    </div>
                </form>
                <div className="mt-8 flex flex-wrap gap-3">
                    <Link
                        to="/product"
                        className="rounded-md bg-stone-900 px-4 py-2 text-sm font-semibold text-white transition hover:bg-stone-700"
                    >
                        Catalog
                    </Link>
                    <Link
                        to="/"
                        className="rounded-md border border-amber-200 bg-white px-4 py-2 text-sm font-semibold text-stone-800 transition hover:bg-amber-50"
                    >
                        Home
                    </Link>
                </div>
            </main>
            <Footer />
        </div>
    );
}

export default NotFoundPage;
