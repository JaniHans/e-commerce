/**
 * Company about page: Naturalamente Amati, mission, team, and social links.
 */
import { Link } from "react-router";
import NavBar from "./NavBar.tsx";
import Footer from "./Footer.tsx";
import PageMeta from "../seo/PageMeta.tsx";
import { ROUTE_META } from "../seo/routeMeta.ts";

const TEAM = [
    { name: "Giulia Rossi", role: "Founder and wax maker" },
    { name: "Marco Bianchi", role: "Markets and wholesale" },
    { name: "Elena Conti", role: "Customer care" },
] as const;

/**
 * Renders company information, mission, team, and social media links.
 */
function About() {
    return (
        <div className="min-h-screen bg-stone-50 text-stone-900">
            <PageMeta title={ROUTE_META.about.title} description={ROUTE_META.about.description} />
            <NavBar />
            <main className="mx-auto max-w-3xl px-4 py-12 sm:px-6 lg:px-8">
                <p className="text-sm font-semibold uppercase tracking-[0.18em] text-amber-700">The house</p>
                <h1 className="mt-2 text-3xl font-semibold text-stone-950 sm:text-4xl">About Naturalamente Amati</h1>
                <p className="mt-4 text-sm leading-7 text-stone-600">
                    Naturalamente Amati S.p.A. is a small Italian beeswax studio behind the Profumo shop.
                    We pour candles from filtered beeswax, keep scents quiet, and sell at markets as well as
                    here online.
                </p>

                <section className="mt-12">
                    <h2 className="text-2xl font-semibold text-stone-950">Mission</h2>
                    <p className="mt-3 text-sm leading-7 text-stone-600">
                        Make candles that burn cleanly, last a full evening, and stay honest about what is in
                        the jar. We would rather explain beeswax than hide behind perfume.
                    </p>
                </section>

                <section className="mt-12">
                    <h2 className="text-2xl font-semibold text-stone-950">Team</h2>
                    <ul className="mt-4 space-y-3">
                        {TEAM.map((member) => (
                            <li key={member.name} className="rounded-md border border-amber-100 bg-white px-4 py-3">
                                <p className="font-semibold text-stone-950">{member.name}</p>
                                <p className="text-sm text-stone-600">{member.role}</p>
                            </li>
                        ))}
                    </ul>
                </section>

                <section className="mt-12">
                    <h2 className="text-2xl font-semibold text-stone-950">Social</h2>
                    <p className="mt-3 text-sm text-stone-600">
                        Follow market dates and new pours on Facebook and Instagram.
                    </p>
                    <div className="mt-4 flex flex-wrap gap-3">
                        <a
                            href="https://www.facebook.com/share/1KKwbgrebU/"
                            className="rounded-md border border-amber-200 bg-white px-4 py-2 text-sm font-semibold text-stone-800 transition hover:bg-amber-50"
                        >
                            Facebook
                        </a>
                        <a
                            href="https://www.instagram.com/naturalmente.amati?igsh=MXhyc2pkbmowaTUzcQ=="
                            className="rounded-md border border-amber-200 bg-white px-4 py-2 text-sm font-semibold text-stone-800 transition hover:bg-amber-50"
                        >
                            Instagram
                        </a>
                        <Link
                            to="/contact"
                            className="rounded-md bg-stone-900 px-4 py-2 text-sm font-semibold text-white transition hover:bg-stone-700"
                        >
                            Contact
                        </Link>
                    </div>
                </section>
            </main>
            <Footer />
        </div>
    );
}

export default About;
