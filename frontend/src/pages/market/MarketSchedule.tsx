/**
 * Upcoming in-person market dates for Naturalamente Amati.
 */
import NavBar from "../../components/NavBar.tsx";
import Footer from "../../components/Footer.tsx";
import PageMeta from "../../seo/PageMeta.tsx";
import { ROUTE_META } from "../../seo/routeMeta.ts";

const marketSchedule = [
    {date: "2026-06-06", city: "Milan", market: "Artigiano Estate", time: "09:00 - 15:00"},
    {date: "2026-06-13", city: "Turin", market: "Weekend Makers Market", time: "10:00 - 16:00"},
    {date: "2026-06-20", city: "Florence", market: "Piazza Craft Fair", time: "09:30 - 14:30"},
];

type MarketScheduleProps = {
    /** When true, render the section only (home already has chrome and an h1). */
    embedded?: boolean;
};

/**
 * Renders the market table. Standalone `/market` gets NavBar, Footer, and an h1.
 */
function MarketSchedule({ embedded = false }: MarketScheduleProps) {
    const heading = embedded ? (
        <h2 className="mt-4 text-3xl font-semibold text-stone-950">Find Profumo at the next market.</h2>
    ) : (
        <h1 className="mt-4 text-3xl font-semibold text-stone-950">Find Profumo at the next market.</h1>
    );

    const body = (
        <section className="bg-white px-4 py-16 sm:px-6 lg:px-8">
            <div className="mx-auto max-w-7xl">
                <div className="max-w-2xl">
                    <p className="text-sm font-semibold uppercase text-amber-700">Marketplace</p>
                    {heading}
                </div>

                <div className="mt-8 overflow-x-auto rounded-md border border-amber-100 shadow-sm">
                    <table className="min-w-full divide-y divide-amber-100 bg-white text-left text-sm">
                        <thead className="bg-amber-50 text-xs uppercase text-stone-600">
                            <tr>
                                <th scope="col" className="px-4 py-3 font-semibold sm:px-6">Date</th>
                                <th scope="col" className="px-4 py-3 font-semibold sm:px-6">City</th>
                                <th scope="col" className="px-4 py-3 font-semibold sm:px-6">Market</th>
                                <th scope="col" className="px-4 py-3 font-semibold sm:px-6">Time</th>
                            </tr>
                        </thead>
                        <tbody className="divide-y divide-amber-100 text-stone-700">
                            {marketSchedule.map((event) => (
                                <tr key={`${event.date}-${event.city}`} className="hover:bg-amber-50/70">
                                    <td className="px-4 py-4 font-medium text-stone-950 sm:px-6">{event.date}</td>
                                    <td className="px-4 py-4 sm:px-6">{event.city}</td>
                                    <td className="px-4 py-4 sm:px-6">{event.market}</td>
                                    <td className="px-4 py-4 sm:px-6">{event.time}</td>
                                </tr>
                            ))}
                        </tbody>
                    </table>
                </div>
            </div>
        </section>
    );

    if (embedded) {
        return body;
    }

    return (
        <div className="min-h-screen bg-stone-50 text-stone-900">
            <PageMeta title={ROUTE_META.market.title} description={ROUTE_META.market.description} />
            <NavBar />
            <main>{body}</main>
            <Footer />
        </div>
    );
}

export default MarketSchedule;
