import { Link } from "react-router";
import NavBar from "../../components/NavBar.tsx";
import Footer from "../../components/Footer.tsx";
import MarketSchedule from "../market/MarketSchedule.tsx";
import ProductPreview from "../product/components/ProductPreview.tsx";


function HomePage() {
    return (
        <div className="min-h-screen bg-[#fffaf0] text-stone-900">
            <NavBar/>
            <main>
                <section className="bg-[#fffaf0] px-4 py-16 sm:px-6 lg:px-8">
                    <div className="mx-auto grid max-w-7xl gap-10 lg:grid-cols-[1.05fr_0.95fr] lg:items-center">
                        <div>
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

                        <div className="overflow-hidden rounded-md border border-amber-100 bg-white shadow-sm">
                            <div className="aspect-[5/4] bg-[radial-gradient(circle_at_50%_30%,#fff5cb_0,#f5cf77_32%,#d09648_58%,#6c4526_100%)] p-8">
                                <div className="grid h-full grid-cols-3 items-end gap-4">
                                    <div className="h-44 rounded-t-full bg-[#fff7dd] shadow-xl shadow-stone-800/20"/>
                                    <div className="h-64 rounded-t-full bg-[#fff3cb] shadow-xl shadow-stone-800/25"/>
                                    <div className="h-52 rounded-t-full bg-[#fff7dd] shadow-xl shadow-stone-800/20"/>
                                </div>
                            </div>
                        </div>
                    </div>
                </section>
                <ProductPreview/>
                <MarketSchedule/>
            </main>
            <Footer/>
        </div>
    );
}

export default HomePage;
