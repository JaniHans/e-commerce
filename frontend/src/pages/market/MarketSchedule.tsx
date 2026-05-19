
const marketSchedule = [
    {date: "2026-06-06", city: "Milan", market: "Artigiano Estate", time: "09:00 - 15:00"},
    {date: "2026-06-13", city: "Turin", market: "Weekend Makers Market", time: "10:00 - 16:00"},
    {date: "2026-06-20", city: "Florence", market: "Piazza Craft Fair", time: "09:30 - 14:30"},
];

function MarketSchedule() {
    return (
        <section className="bg-white px-4 py-16 sm:px-6 lg:px-8">
            <div className="mx-auto max-w-7xl">
                <div className="max-w-2xl">
                    <p className="text-sm font-semibold uppercase text-amber-700">Marketplace</p>
                    <h2 className="mt-4 text-3xl font-semibold text-stone-950">Find Profumo at the next market.</h2>
                </div>

                <div className="mt-8 overflow-hidden rounded-md border border-amber-100 shadow-sm">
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
                                    <td className="whitespace-nowrap px-4 py-4 font-medium text-stone-950 sm:px-6">{event.date}</td>
                                    <td className="px-4 py-4 sm:px-6">{event.city}</td>
                                    <td className="px-4 py-4 sm:px-6">{event.market}</td>
                                    <td className="whitespace-nowrap px-4 py-4 sm:px-6">{event.time}</td>
                                </tr>
                            ))}
                        </tbody>
                    </table>
                </div>
            </div>
        </section>
    );
}

export default MarketSchedule;
