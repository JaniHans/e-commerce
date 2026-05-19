function NavBar() {
    return (
        <header className="sticky top-0 z-50 border-b border-amber-100 bg-[#fffaf0]/95 shadow-sm backdrop-blur">
            <nav className="mx-auto flex max-w-7xl items-center gap-4 px-4 py-3 sm:px-6 lg:px-8">
                <div className="flex min-w-0 flex-1 items-center gap-4">
                    <a href="/" className="flex shrink-0 items-center" aria-label="Profumo home">
                        <img src="" alt="company logo"/>
                    </a>
                    <a
                        href="/product"
                        className="rounded-md px-3 py-2 text-sm font-semibold text-stone-800 transition hover:bg-amber-100 hover:text-stone-950"
                    >
                        Products
                    </a>
                </div>

                <form className="hidden flex-[1.4] items-center md:flex" role="search">
                    <label htmlFor="site-search" className="sr-only">Search products</label>
                    <div className="flex w-full items-center rounded-full border border-amber-200 bg-white px-4 py-2 shadow-inner">
                        <svg className="h-4 w-4 text-amber-700" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                            <path d="m21 21-4.35-4.35m2.35-5.15a7.5 7.5 0 1 1-15 0 7.5 7.5 0 0 1 15 0Z" stroke="currentColor" strokeWidth="2" strokeLinecap="round"/>
                        </svg>
                        <input
                            id="site-search"
                            name="search"
                            type="search"
                            placeholder="Search candles"
                            className="w-full bg-transparent px-3 text-sm text-stone-800 outline-none placeholder:text-stone-400"
                        />
                    </div>
                </form>

                <div className="flex flex-1 items-center justify-end gap-2">
                    <a
                        href="/cart"
                        className="rounded-full border border-amber-200 bg-white p-2.5 text-stone-800 shadow-sm transition hover:bg-amber-100"
                        aria-label="Cart"
                    >
                        <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                            <path d="M6.5 6h14l-1.4 8.4a2 2 0 0 1-2 1.6H9a2 2 0 0 1-2-1.7L5.3 3H3" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"/>
                            <path d="M9 21a1 1 0 1 0 0-2 1 1 0 0 0 0 2Zm8 0a1 1 0 1 0 0-2 1 1 0 0 0 0 2Z" fill="currentColor"/>
                        </svg>
                    </a>

                    <div className="group relative">
                        <button
                            type="button"
                            className="rounded-full border border-amber-200 bg-white p-2.5 text-stone-800 shadow-sm transition hover:bg-amber-100 focus:outline-none focus:ring-2 focus:ring-amber-500"
                            aria-label="User menu"
                        >
                            <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                                <path d="M20 21a8 8 0 0 0-16 0m12-13a4 4 0 1 1-8 0 4 4 0 0 1 8 0Z" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"/>
                            </svg>
                        </button>
                        <div className="invisible absolute right-0 mt-3 w-40 rounded-md border border-amber-100 bg-white p-1 opacity-0 shadow-lg transition group-hover:visible group-hover:opacity-100 group-focus-within:visible group-focus-within:opacity-100">
                            <a href="/login" className="block rounded px-3 py-2 text-sm font-medium text-stone-700 hover:bg-amber-50 hover:text-stone-950">Log in</a>
                            <a href="/register" className="block rounded px-3 py-2 text-sm font-medium text-stone-700 hover:bg-amber-50 hover:text-stone-950">Register</a>
                        </div>
                    </div>
                </div>
            </nav>
            <form className="border-t border-amber-100 px-4 py-3 md:hidden" role="search">
                <label htmlFor="mobile-site-search" className="sr-only">Search products</label>
                <input
                    id="mobile-site-search"
                    name="search"
                    type="search"
                    placeholder="Search candles"
                    className="w-full rounded-full border border-amber-200 bg-white px-4 py-2 text-sm text-stone-800 outline-none placeholder:text-stone-400 focus:ring-2 focus:ring-amber-500"
                />
            </form>
        </header>
    );
}

export default NavBar;
