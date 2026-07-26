/**
 * Interactive 1–5 star rating control for product cards.
 */
import { useState } from "react";

type ProductStarRatingProps = {
    /** Currently selected rating (1–5), or 0 when none selected. */
    value: number;
    /** True while a submit request is in flight. */
    disabled?: boolean;
    /** Called when the user picks a star. */
    onRate: (rating: number) => void;
};

/**
 * Renders five clickable stars. Parent should stop Link navigation around this control.
 */
function ProductStarRating({ value, disabled = false, onRate }: ProductStarRatingProps) {
    const [hovered, setHovered] = useState(0);
    const filledUpTo = hovered > 0 ? hovered : value;

    return (
        <div
            className="flex items-center gap-0.5"
            role="group"
            aria-label="Rate this product"
            onMouseLeave={() => setHovered(0)}
        >
            {[1, 2, 3, 4, 5].map((star) => {
                const filled = star <= filledUpTo;
                return (
                    <button
                        key={star}
                        type="button"
                        disabled={disabled}
                        aria-label={`Rate ${star} out of 5`}
                        aria-pressed={value === star}
                        className={`p-0.5 text-lg leading-none transition disabled:cursor-not-allowed disabled:opacity-60 ${
                            filled ? "text-amber-500" : "text-stone-300 hover:text-amber-400"
                        }`}
                        onMouseEnter={() => setHovered(star)}
                        onClick={(event) => {
                            event.preventDefault();
                            event.stopPropagation();
                            onRate(star);
                        }}
                    >
                        {filled ? "★" : "☆"}
                    </button>
                );
            })}
        </div>
    );
}

export default ProductStarRating;
