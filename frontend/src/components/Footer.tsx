import { Link } from "react-router";

function Footer() {
    return (
        <footer className="border-t border-amber-100 bg-stone-950 px-4 py-12 text-stone-100 sm:px-6 lg:px-8">
            <div className="mx-auto grid max-w-7xl gap-10 md:grid-cols-2">
                <div>
                    <h2 className="text-2xl font-semibold">Naturalmente Amati S.p.A</h2>
                    <div className="mt-5 space-y-2 text-sm leading-6 text-stone-300">
                        <p>Naturalamente Amati</p>
                        <p>Address placeholder</p>
                        <p>Address placeholder</p>
                        <p>email placeholder</p>
                        <p>Register Code</p>
                    </div>
                    <div className="mt-6 flex items-center gap-3">
                        <span className="inline-flex h-9 w-14 items-center justify-center rounded border border-stone-700 bg-white text-xs font-bold text-stone-950">MC</span>
                        <span className="inline-flex h-9 w-16 items-center justify-center rounded border border-stone-700 bg-white text-xs font-bold text-blue-900">VISA</span>
                    </div>
                    <p className="mt-8 text-xs text-stone-400">Copyright by 2026 Naturalmente Amati, Italy. All rights reserved.</p>
                </div>

                <div className="md:text-right">
                    <h2 className="text-2xl font-semibold">Visit</h2>
                    <div className="mt-5 space-y-2 text-sm leading-6 text-stone-300">
                        <p>
                            <Link to="/about" className="hover:text-amber-200">
                                About
                            </Link>
                        </p>
                    </div>
                    <div className="mt-6 flex items-center gap-3 md:justify-end">
                        <a href="https://www.facebook.com/share/1KKwbgrebU/" className="inline-flex h-10 w-10 items-center justify-center rounded-full border border-stone-700 text-stone-200 transition hover:border-amber-200 hover:text-amber-200" aria-label="Facebook">
                            <svg className="h-5 w-5" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
                                <path d="M14 8h2V5h-2c-2.2 0-4 1.8-4 4v2H8v3h2v7h3v-7h2.4l.6-3h-3V9c0-.6.4-1 1-1Z"/>
                            </svg>
                        </a>
                        <a href="https://www.instagram.com/naturalmente.amati?igsh=MXhyc2pkbmowaTUzcQ==" className="inline-flex h-10 w-10 items-center justify-center rounded-full border border-stone-700 text-stone-200 transition hover:border-amber-200 hover:text-amber-200" aria-label="Instagram">
                            <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                                <rect x="4" y="4" width="16" height="16" rx="5" stroke="currentColor" strokeWidth="2"/>
                                <circle cx="12" cy="12" r="3.5" stroke="currentColor" strokeWidth="2"/>
                                <circle cx="17" cy="7" r="1" fill="currentColor"/>
                            </svg>
                        </a>
                    </div>
                </div>
            </div>
        </footer>
    );
}

export default Footer;
