import { Link } from "react-router";

function ProductPreview() {
    return (
        <section className="bg-[#fffaf0] px-4 py-16 sm:px-6 lg:px-8">
            <div className="mx-auto grid max-w-7xl gap-10 lg:grid-cols-[1fr_1.1fr] lg:items-center">
                <div className="overflow-hidden rounded-md border border-amber-100 bg-white shadow-sm">
                    <div className="aspect-[4/3] bg-[radial-gradient(circle_at_35%_30%,#ffe9ad_0,#f6cf7f_24%,#c99645_46%,#7a4f25_72%,#392719_100%)]">
                        <div className="flex h-full items-end justify-center p-8">
                            <div className="h-56 w-40 rounded-t-full border border-amber-200 bg-[#fff6d8] shadow-2xl shadow-stone-700/25">
                                <div className="mx-auto mt-10 h-20 w-20 rounded-full bg-[#f2c45f] shadow-inner"/>
                                <div className="mx-auto mt-5 h-14 w-24 rounded-t-full bg-[#e7b84f]"/>
                            </div>
                        </div>
                    </div>
                </div>

                <div className="max-w-2xl">
                    <p className="text-sm font-semibold uppercase text-amber-700">Bee wax candles</p>
                    <h2 className="mt-4 text-3xl font-semibold text-stone-950 sm:text-4xl">Warm light, clean ingredients, simple rituals.</h2>
                    <p className="mt-5 text-base leading-7 text-stone-700">
                        A first product preview for Profumo's candle collection, shaped around soft honey tones, readable contrast, and a calm storefront layout.
                    </p>
                    <Link
                        to="/product"
                        className="mt-8 inline-flex items-center rounded-md bg-stone-900 px-5 py-3 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700"
                    >
                        Browse products
                    </Link>
                </div>
            </div>
        </section>
    );
}

export default ProductPreview;
