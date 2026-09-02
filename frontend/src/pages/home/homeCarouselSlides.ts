/**
 * Static lifestyle slides for the home hero carousel.
 *
 * Images are Vite-bundled assets so production URLs include a content hash.
 */
import holidayCollection from "../../assets/home/holiday-collection.jpg";
import lavenderGiftBox from "../../assets/home/lavender-gift-box.jpg";

/**
 * One promotional photograph shown in the home carousel.
 */
export type HomeCarouselSlide = {
    /** Vite-resolved image URL. */
    readonly src: string;
    /** Meaningful description for assistive technology. */
    readonly alt: string;
    /** Short visible caption; not a product link. */
    readonly caption: string;
};

/** Ordered pair of home hero photographs. */
export const HOME_CAROUSEL_SLIDES = [
    {
        src: holidayCollection,
        alt: "Handmade gingerbread-shaped wax figures and ribbed Christmas tree candles on wooden chests with fairy lights",
        caption: "Holiday collection",
    },
    {
        src: lavenderGiftBox,
        alt: "Open wooden gift box of honey and lavender wax melts with fairy lights and a Lavanda card",
        caption: "Lavanda gift set",
    },
] as const satisfies readonly HomeCarouselSlide[];
