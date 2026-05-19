import NavBar from "../../components/NavBar.tsx";
import Footer from "../../components/Footer.tsx";

function ProductPage() {
    return (
        <div className="min-h-screen bg-[#fffaf0] text-stone-900">
            <NavBar/>
            <main className="px-4 py-16 sm:px-6 lg:px-8">
                <section className="mx-auto grid max-w-7xl gap-10 lg:grid-cols-[1fr_1fr] lg:items-center">
                    <div className="overflow-hidden rounded-md border border-amber-100 bg-white shadow-sm">
                        <div className="aspect-square bg-[radial-gradient(circle_at_50%_30%,#fff3c4_0,#f0c261_34%,#c08a3e_62%,#5d3d24_100%)] p-10">
                            <div className="mx-auto flex h-full max-w-md items-end justify-center rounded-md bg-white/20 p-8">
                                <div className="h-72 w-52 rounded-t-full border border-amber-200 bg-[#fff6d8] shadow-2xl shadow-stone-700/25">
                                    <div className="mx-auto mt-14 h-24 w-24 rounded-full bg-[#f2c45f] shadow-inner"/>
                                    <div className="mx-auto mt-8 h-16 w-28 rounded-t-full bg-[#e7b84f]"/>
                                </div>
                            </div>
                        </div>
                    </div>

                    <div>
                        <p className="text-sm font-semibold uppercase text-amber-700">Profumo candle</p>
                        <h1 className="mt-4 text-4xl font-semibold text-stone-950 sm:text-5xl">Natural bee wax candle</h1>
                        <p className="mt-5 text-lg leading-8 text-stone-700">
                            A product detail scaffold for the first candle page. Keep the final content focused on materials, burn time, scent profile, and care instructions.
                        </p>
                        <div className="mt-8 flex flex-wrap items-center gap-3">
                            <a href="/cart" className="rounded-md bg-stone-900 px-5 py-3 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700">
                                Add to cart
                            </a>
                            <a href="/" className="rounded-md border border-amber-200 bg-white px-5 py-3 text-sm font-semibold text-stone-800 transition hover:bg-amber-50">
                                Back home
                            </a>
                        </div>
                    </div>
                </section>
            </main>
            <Footer/>
        </div>
    );
}

export default ProductPage;
