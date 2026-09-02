/**
 * Accessible two-slide home hero carousel.
 *
 * Follows the WAI-ARIA carousel pattern: named region, previous/next controls,
 * slide indicators, and a pause toggle. Autoplay is off when the user pauses,
 * when the pointer is over the region, when keyboard focus is inside it, or
 * when the system requests reduced motion. Pointer leave does not resume
 * autoplay while focus remains on the controls, and the reverse is also true.
 */
import { useEffect, useState, type FocusEvent, type KeyboardEvent } from "react";
import { HOME_CAROUSEL_SLIDES } from "./homeCarouselSlides.ts";

const AUTOPLAY_MS = 6000;
const SLIDE_COUNT = HOME_CAROUSEL_SLIDES.length;

const CONTROL_BUTTON_CLASS =
    "rounded-full border border-amber-100 bg-white/90 p-2 text-stone-800 shadow-sm transition hover:bg-white focus:outline-none focus-visible:ring-2 focus-visible:ring-amber-500";

/**
 * Wraps a slide index into the valid range.
 *
 * @param index - Requested slide index, possibly out of range
 * @returns Index in `0 .. SLIDE_COUNT - 1`
 */
function wrapSlideIndex(index: number): number {
    return (index + SLIDE_COUNT) % SLIDE_COUNT;
}

/**
 * Subscribes to the reduced-motion media query so autoplay can stay disabled.
 *
 * @returns Whether the user prefers reduced motion
 */
function usePrefersReducedMotion(): boolean {
    const [reduced, setReduced] = useState(
        () => window.matchMedia("(prefers-reduced-motion: reduce)").matches,
    );

    useEffect(() => {
        const media = window.matchMedia("(prefers-reduced-motion: reduce)");
        function sync(): void {
            setReduced(media.matches);
        }
        media.addEventListener("change", sync);
        return () => media.removeEventListener("change", sync);
    }, []);

    return reduced;
}

/**
 * Renders the home lifestyle carousel with keyboard and autoplay controls.
 */
function HomeCarousel() {
    const reducedMotion = usePrefersReducedMotion();
    const [index, setIndex] = useState(0);
    const [userPaused, setUserPaused] = useState(false);
    const [pointerPaused, setPointerPaused] = useState(false);
    const [focusPaused, setFocusPaused] = useState(false);
    const autoplay = !reducedMotion && !userPaused && !pointerPaused && !focusPaused;

    useEffect(() => {
        if (!autoplay) {
            return;
        }
        const timer = window.setInterval(() => {
            setIndex((current) => wrapSlideIndex(current + 1));
        }, AUTOPLAY_MS);
        return () => window.clearInterval(timer);
    }, [autoplay]);

    function goTo(nextIndex: number): void {
        setIndex(wrapSlideIndex(nextIndex));
    }

    function handleKeyDown(event: KeyboardEvent<HTMLDivElement>): void {
        if (event.key === "ArrowRight") {
            event.preventDefault();
            goTo(index + 1);
        } else if (event.key === "ArrowLeft") {
            event.preventDefault();
            goTo(index - 1);
        }
    }

    function handleBlur(event: FocusEvent<HTMLDivElement>): void {
        const nextTarget = event.relatedTarget;
        if (nextTarget instanceof Node && event.currentTarget.contains(nextTarget)) {
            return;
        }
        setFocusPaused(false);
    }

    return (
        <div
            role="region"
            aria-roledescription="carousel"
            aria-label="Featured collections"
            aria-live="off"
            className="relative"
            onMouseEnter={() => setPointerPaused(true)}
            onMouseLeave={() => setPointerPaused(false)}
            onFocus={() => setFocusPaused(true)}
            onBlur={handleBlur}
            onKeyDown={handleKeyDown}
        >
            <div className="relative aspect-[4/3] overflow-hidden rounded-md border border-amber-100 bg-amber-50 sm:aspect-[2/1]">
                {HOME_CAROUSEL_SLIDES.map((slide, slideIndex) => {
                    const isActive = slideIndex === index;
                    return (
                        <div
                            key={slide.caption}
                            role="group"
                            aria-roledescription="slide"
                            aria-label={`${slideIndex + 1} of ${SLIDE_COUNT}`}
                            aria-hidden={!isActive}
                            className={`absolute inset-0 ${isActive ? "opacity-100" : "pointer-events-none opacity-0"} ${reducedMotion ? "" : "transition-opacity duration-500"}`}
                        >
                            <img
                                src={slide.src}
                                alt={isActive ? slide.alt : ""}
                                className="h-full w-full object-cover object-center"
                            />
                            <p className="absolute inset-x-0 bottom-0 bg-gradient-to-t from-stone-950/70 to-transparent px-4 py-3 text-sm font-semibold text-white">
                                {slide.caption}
                            </p>
                        </div>
                    );
                })}
                <button
                    type="button"
                    className={`${CONTROL_BUTTON_CLASS} absolute top-1/2 left-3 -translate-y-1/2`}
                    aria-label="Previous slide"
                    onClick={() => goTo(index - 1)}
                >
                    <Chevron direction="previous" />
                </button>
                <button
                    type="button"
                    className={`${CONTROL_BUTTON_CLASS} absolute top-1/2 right-3 -translate-y-1/2`}
                    aria-label="Next slide"
                    onClick={() => goTo(index + 1)}
                >
                    <Chevron direction="next" />
                </button>
                {!reducedMotion && (
                    <button
                        type="button"
                        className={`${CONTROL_BUTTON_CLASS} absolute top-3 right-3`}
                        aria-label={userPaused ? "Play slides" : "Pause slides"}
                        onClick={() => setUserPaused((paused) => !paused)}
                    >
                        {userPaused ? <PlayIcon /> : <PauseIcon />}
                    </button>
                )}
            </div>
            <div className="mt-3 flex justify-center gap-2">
                {HOME_CAROUSEL_SLIDES.map((slide, slideIndex) => {
                    const isCurrent = slideIndex === index;
                    return (
                        <button
                            key={slide.caption}
                            type="button"
                            className={`h-2.5 w-2.5 rounded-full focus:outline-none focus-visible:ring-2 focus-visible:ring-amber-500 ${isCurrent ? "bg-stone-800" : "bg-amber-200 hover:bg-amber-300"}`}
                            aria-label={`Show ${slide.caption}`}
                            aria-current={isCurrent ? "true" : undefined}
                            onClick={() => goTo(slideIndex)}
                        />
                    );
                })}
            </div>
        </div>
    );
}

type ChevronProps = {
    direction: "previous" | "next";
};

/**
 * Decorative chevron for previous and next controls.
 */
function Chevron({ direction }: ChevronProps) {
    const isNext = direction === "next";
    return (
        <svg className="h-5 w-5" viewBox="0 0 20 20" fill="currentColor" aria-hidden="true">
            {isNext ? (
                <path
                    fillRule="evenodd"
                    d="M7.22 14.78a.75.75 0 0 1 0-1.06L10.94 10 7.22 6.28a.75.75 0 0 1 1.06-1.06l4.25 4.25a.75.75 0 0 1 0 1.06l-4.25 4.25a.75.75 0 0 1-1.06 0Z"
                    clipRule="evenodd"
                />
            ) : (
                <path
                    fillRule="evenodd"
                    d="M12.78 14.78a.75.75 0 0 1-1.06 0L7.47 10.53a.75.75 0 0 1 0-1.06l4.25-4.25a.75.75 0 1 1 1.06 1.06L9.06 10l3.72 3.72a.75.75 0 0 1 0 1.06Z"
                    clipRule="evenodd"
                />
            )}
        </svg>
    );
}

/**
 * Pause glyph for the autoplay toggle.
 */
function PauseIcon() {
    return (
        <svg className="h-4 w-4" viewBox="0 0 20 20" fill="currentColor" aria-hidden="true">
            <path d="M5.75 4.5A.75.75 0 0 0 5 5.25v9.5a.75.75 0 0 0 .75.75h1.5a.75.75 0 0 0 .75-.75v-9.5A.75.75 0 0 0 7.25 4.5h-1.5Zm7 0a.75.75 0 0 0-.75.75v9.5a.75.75 0 0 0 .75.75h1.5a.75.75 0 0 0 .75-.75v-9.5a.75.75 0 0 0-.75-.75h-1.5Z" />
        </svg>
    );
}

/**
 * Play glyph for the autoplay toggle.
 */
function PlayIcon() {
    return (
        <svg className="h-4 w-4" viewBox="0 0 20 20" fill="currentColor" aria-hidden="true">
            <path d="M6.3 3.2a.75.75 0 0 1 1.14-.67l10 6.25a.75.75 0 0 1 0 1.34l-10 6.25A.75.75 0 0 1 6.3 15.7V3.2Z" />
        </svg>
    );
}

export default HomeCarousel;
