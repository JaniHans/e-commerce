/**
 * Per-route document metadata using React 19 native title and meta hoisting.
 */
import { documentTitle, metaDescription } from "./documentTitle.ts";

export type PageMetaProps = {
    /** Page-specific title without the brand suffix. */
    title: string;
    /** Unique description; clamped to 155–160 characters. */
    description: string;
};

/**
 * Renders a unique `<title>` and description `<meta>` for the current route.
 */
function PageMeta({ title, description }: PageMetaProps) {
    return (
        <>
            <title>{documentTitle(title)}</title>
            <meta name="description" content={metaDescription(description)} />
        </>
    );
}

export default PageMeta;
