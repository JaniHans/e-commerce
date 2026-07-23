/**
 * Shared product image rendering with null-safe placeholder.
 */
type ProductImageProps = {
    imageUrl: string | null | undefined;
    name: string;
    className?: string;
};

/**
 * Renders a product image or a honey-tone placeholder when imageUrl is missing.
 */
function ProductImage({ imageUrl, name, className = "" }: ProductImageProps) {
    console.log("imageUrl", imageUrl);
    if (imageUrl) {
        return (
            <img
                src={imageUrl}
                alt={name}
                className={`h-full w-full object-cover ${className}`}
            />
        );
    }

    return (
        <div
            className={`flex h-full w-full items-center justify-center bg-[radial-gradient(circle_at_50%_30%,#fff3c4_0,#f0c261_34%,#c08a3e_62%,#5d3d24_100%)] ${className}`}
            role="img"
            aria-label={name}
        >
            <span className="px-4 text-center text-sm font-semibold text-white/90">{name}</span>
        </div>
    );
}

export default ProductImage;
