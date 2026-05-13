import {Link} from "react-router";

function HomePage() {
    return (
        <div className="min-h-screen bg-[#f7f3eb] text-stone-900">
            <header className="border-b border-[#d7c3a5] bg-[#fbf8f2]">
                <div className="mx-auto flex w-full max-w-7xl items-center gap-3 px-4 py-3 sm:px-6 lg:px-8">
                    <div className="flex items-center gap-3">
                        <button
                            type="button"
                            aria-label="Open product menu"
                            className="flex h-11 w-11 items-center justify-center rounded-full border border-[#d7c3a5] bg-white text-stone-900 transition hover:bg-[#f3eadb]"
                        >
                            <svg aria-hidden="true" viewBox="0 0 24 24" className="h-5 w-5 fill-none stroke-current stroke-[1.8]">
                                <path d="M4 7h16M4 12h16M4 17h16" strokeLinecap="round" strokeLinejoin="round" />
                            </svg>
                        </button>

                        <Link to="/" className="flex items-center gap-3">
                            <div className="flex h-11 w-11 items-center justify-center rounded-full bg-[#d8c1a1] font-serif text-lg text-stone-950">
                                NA
                            </div>
                            <div className="hidden min-[420px]:block">
                                <p className="font-serif text-lg leading-none text-stone-950">Naturalmente Amati</p>
                                <p className="mt-1 text-[10px] uppercase tracking-[0.32em] text-stone-500">Beeswax candle studio</p>
                            </div>
                        </Link>
                    </div>

                    <form className="flex min-w-0 flex-1 items-center">
                        <label htmlFor="homepage-search" className="sr-only">Search products</label>
                        <div className="flex w-full items-center gap-3 rounded-full border border-[#d7c3a5] bg-white px-4 py-3 shadow-sm shadow-[#d7c3a5]/20">
                            <svg aria-hidden="true" viewBox="0 0 24 24" className="h-5 w-5 shrink-0 fill-none stroke-stone-500 stroke-[1.8]">
                                <path d="m21 21-4.35-4.35M10.5 18a7.5 7.5 0 1 1 0-15 7.5 7.5 0 0 1 0 15Z" strokeLinecap="round" strokeLinejoin="round" />
                            </svg>
                            <input
                                id="homepage-search"
                                type="search"
                                placeholder="Search candles, gift sets, rituals"
                                className="w-full min-w-0 bg-transparent text-sm text-stone-800 outline-none placeholder:text-stone-400"
                            />
                        </div>
                    </form>

                    <div className="flex items-center gap-2">
                        <Link
                            to="/login"
                            aria-label="Login"
                            className="flex h-11 w-11 items-center justify-center rounded-full border border-[#d7c3a5] bg-white text-stone-900 transition hover:bg-[#f3eadb]"
                        >
                            <svg aria-hidden="true" viewBox="0 0 24 24" className="h-5 w-5 fill-none stroke-current stroke-[1.8]">
                                <path d="M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8Zm-7 8a7 7 0 1 1 14 0" strokeLinecap="round" strokeLinejoin="round" />
                            </svg>
                        </Link>

                        <Link
                            to="/register"
                            aria-label="Register"
                            className="flex h-11 w-11 items-center justify-center rounded-full border border-[#d7c3a5] bg-white text-stone-900 transition hover:bg-[#f3eadb]"
                        >
                            <svg aria-hidden="true" viewBox="0 0 24 24" className="h-5 w-5 fill-none stroke-current stroke-[1.8]">
                                <path d="M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8Zm-7 8a7 7 0 0 1 11.5-5.43M19 8v6M16 11h6" strokeLinecap="round" strokeLinejoin="round" />
                            </svg>
                        </Link>

                        <button
                            type="button"
                            aria-label="Cart"
                            className="flex h-11 w-11 items-center justify-center rounded-full border border-[#d7c3a5] bg-[#1f1a17] text-[#f7f3eb] transition hover:bg-[#342a24]"
                        >
                            <svg aria-hidden="true" viewBox="0 0 24 24" className="h-5 w-5 fill-none stroke-current stroke-[1.8]">
                                <path d="M3 4h2.2a1 1 0 0 1 .98.8L7 9m0 0h10.8a1 1 0 0 0 .97-.76L20 4.5H6.2M7 9l1.2 6.2a1 1 0 0 0 .98.8h7.82M10 20a1 1 0 1 1 0-2 1 1 0 0 1 0 2Zm7 0a1 1 0 1 1 0-2 1 1 0 0 1 0 2Z" strokeLinecap="round" strokeLinejoin="round" />
                            </svg>
                        </button>
                    </div>
                </div>
            </header>

            <main className="mx-auto flex w-full max-w-7xl flex-col gap-12 px-4 py-8 sm:px-6 lg:gap-16 lg:px-8 lg:py-10">
                <section className="grid gap-6 lg:grid-cols-[1.35fr_0.65fr]">
                    <div className="rounded-[2rem] border border-[#d7c3a5] bg-[#e9d6ba]/50 p-4 sm:p-6 lg:p-8">
                        <div className="flex h-[320px] flex-col justify-between rounded-[1.5rem] border border-dashed border-[#bea077] bg-[linear-gradient(180deg,#f7f3eb_0%,#ecd9bc_100%)] p-6 sm:h-[400px] sm:p-8">
                            <div className="max-w-xl">
                                <p className="text-xs uppercase tracking-[0.32em] text-stone-500">Seasonal collection</p>
                                <h1 className="mt-4 max-w-lg font-serif text-3xl leading-tight text-stone-950 sm:text-5xl">
                                    Quiet light for slow evenings and natural homes.
                                </h1>
                                <p className="mt-4 max-w-md text-sm leading-7 text-stone-600 sm:text-base">
                                    Product carousel placeholder for beeswax pillars, gift bundles, and small-batch candle imagery.
                                </p>
                            </div>

                            <div className="flex items-center justify-between">
                                <div className="flex items-center gap-2">
                                    <span className="h-2.5 w-8 rounded-full bg-stone-900" />
                                    <span className="h-2.5 w-2.5 rounded-full bg-stone-400" />
                                    <span className="h-2.5 w-2.5 rounded-full bg-stone-400" />
                                </div>
                                <p className="text-xs uppercase tracking-[0.28em] text-stone-500">Carousel reserved</p>
                            </div>
                        </div>
                    </div>

                    <aside className="rounded-[2rem] border border-[#d7c3a5] bg-white/80 p-6 sm:p-8">
                        <div className="flex h-full flex-col justify-between gap-8">
                            <div>
                                <p className="text-xs uppercase tracking-[0.32em] text-stone-500">Shop mood</p>
                                <h2 className="mt-4 font-serif text-2xl text-stone-950">Minimal storefront, warm materials, clear navigation.</h2>
                            </div>

                            <div className="space-y-4">
                                <div className="rounded-2xl border border-[#e4d4bd] bg-[#fbf8f2] px-4 py-4">
                                    <p className="text-sm font-medium text-stone-900">Pure beeswax</p>
                                    <p className="mt-1 text-sm text-stone-600">Natural texture and honey-toned finish.</p>
                                </div>
                                <div className="rounded-2xl border border-[#e4d4bd] bg-[#fbf8f2] px-4 py-4">
                                    <p className="text-sm font-medium text-stone-900">Small batches</p>
                                    <p className="mt-1 text-sm text-stone-600">Made for slower, more intentional gifting.</p>
                                </div>
                                <div className="rounded-2xl border border-[#e4d4bd] bg-[#fbf8f2] px-4 py-4">
                                    <p className="text-sm font-medium text-stone-900">Reusable shell</p>
                                    <p className="mt-1 text-sm text-stone-600">The same header and footer can carry your other SPA pages.</p>
                                </div>
                            </div>
                        </div>
                    </aside>
                </section>

                <section className="grid gap-6 lg:grid-cols-[0.95fr_1.05fr]">
                    <div className="rounded-[2rem] border border-[#d7c3a5] bg-white/80 p-6 sm:p-8">
                        <p className="text-xs uppercase tracking-[0.32em] text-stone-500">Family story</p>
                        <h2 className="mt-4 font-serif text-3xl text-stone-950">A homegrown beeswax candle shop built around ritual and warmth.</h2>
                    </div>

                    <div className="rounded-[2rem] border border-[#d7c3a5] bg-[#fbf8f2] p-6 sm:p-8">
                        <p className="max-w-2xl text-sm leading-7 text-stone-600 sm:text-base">
                            This section is the placeholder for your family story: why the candles are made, what natural materials matter to your shop, and how the brand connects craft, gifting, and a calm home atmosphere.
                        </p>
                    </div>
                </section>
            </main>

            <footer className="border-t border-[#d7c3a5] bg-white/70">
                <div className="mx-auto flex w-full max-w-7xl flex-col gap-6 px-4 py-8 sm:px-6 lg:flex-row lg:items-center lg:justify-between lg:px-8">
                    <div>
                        <p className="font-serif text-lg text-stone-950">Naturalmente Amati</p>
                        <p className="mt-2 text-sm text-stone-600">Contact placeholder for email, phone, and shop address.</p>
                    </div>

                    <div className="flex items-center gap-3">
                        <a
                            href="#"
                            aria-label="Facebook"
                            className="flex h-11 w-11 items-center justify-center rounded-full border border-[#d7c3a5] bg-[#fbf8f2] text-stone-900 transition hover:bg-[#f3eadb]"
                        >
                            <span className="text-sm font-semibold">f</span>
                        </a>
                        <a
                            href="#"
                            aria-label="Instagram"
                            className="flex h-11 w-11 items-center justify-center rounded-full border border-[#d7c3a5] bg-[#fbf8f2] text-stone-900 transition hover:bg-[#f3eadb]"
                        >
                            <span className="text-sm font-semibold">ig</span>
                        </a>
                    </div>
                </div>
            </footer>
        </div>
    );
}

export default HomePage;
