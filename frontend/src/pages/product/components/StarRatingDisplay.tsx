/**
 * Read-only star rendering for a rating that has already been given.
 *
 * The interactive counterpart is ProductStarRating, which renders buttons; this one is
 * plain text so a list of reviews adds no focusable elements per row.
 */
type StarRatingDisplayProps = {
    /** Rating to show, 1–5. */
    value: number;
    /** Tailwind text size class, so the same component fits headings and list rows. */
    size?: string;
};

/**
 * Renders five stars filled up to the given rating.
 */
function StarRatingDisplay({ value, size = "text-base" }: StarRatingDisplayProps) {
    return (
        <span
            className={`inline-flex items-center gap-0.5 leading-none text-amber-500 ${size}`}
            aria-label={`Rated ${value} out of 5`}
        >
            {[1, 2, 3, 4, 5].map((star) => (
                <span key={star} aria-hidden="true" className={star <= value ? "" : "text-stone-300"}>
                    {star <= value ? "★" : "☆"}
                </span>
            ))}
        </span>
    );
}

export default StarRatingDisplay;
