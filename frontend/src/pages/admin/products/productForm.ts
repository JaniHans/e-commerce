/**
 * Shared admin product form values, validation, and create-request mapping.
 *
 * Kept out of the field component so Fast Refresh can treat that file as
 * component-only.
 */

export type ProductFormValues = {
    name: string;
    description: string;
    price: string;
    stockQuantity: string;
    brand: string;
    weightGrams: string;
    lengthMm: string;
    widthMm: string;
    heightMm: string;
    categoryId: string;
    imageKey: string;
};

export const EMPTY_PRODUCT_FORM: ProductFormValues = {
    name: "",
    description: "",
    price: "",
    stockQuantity: "",
    brand: "",
    weightGrams: "",
    lengthMm: "",
    widthMm: "",
    heightMm: "",
    categoryId: "",
    imageKey: "",
};

/**
 * Client-side validation aligned with OpenAPI create constraints.
 *
 * @param values - Current form strings.
 * @returns An error message, or null when the form is valid.
 */
export function validateCreateForm(values: ProductFormValues): string | null {
    if (!values.name.trim() || values.name.length > 255) {
        return "Name is required (max 255 characters).";
    }
    if (!values.description.trim() || values.description.length > 2000) {
        return "Description is required (max 2000 characters).";
    }
    const price = Number(values.price);
    if (!Number.isFinite(price) || price < 0) {
        return "Price must be a number ≥ 0.";
    }
    const stock = Number(values.stockQuantity);
    if (!Number.isFinite(stock) || stock < 0 || !Number.isInteger(stock)) {
        return "Stock quantity must be an integer ≥ 0.";
    }
    if (!values.brand.trim() || values.brand.length > 255) {
        return "Brand is required (max 255 characters).";
    }
    const weight = Number(values.weightGrams);
    if (!Number.isFinite(weight) || weight < 0 || !Number.isInteger(weight)) {
        return "Weight (grams) must be an integer ≥ 0.";
    }
    if (!values.imageKey.trim() || values.imageKey.length > 512) {
        return "Image key is required (S3 object key, max 512 characters).";
    }
    for (const [label, raw] of [
        ["Length (mm)", values.lengthMm],
        ["Width (mm)", values.widthMm],
        ["Height (mm)", values.heightMm],
    ] as const) {
        if (raw.trim() === "") continue;
        const n = Number(raw);
        if (!Number.isFinite(n) || n < 0 || !Number.isInteger(n)) {
            return `${label} must be an integer ≥ 0 when provided.`;
        }
    }
    return null;
}

function optionalNonNegativeInt(raw: string): number | undefined {
    if (!raw.trim()) return undefined;
    const n = Number(raw);
    return Number.isFinite(n) ? Math.trunc(n) : undefined;
}

/**
 * Maps form values to a create request body.
 *
 * @param values - Validated form strings.
 * @returns Body for POST /api/admin/products.
 */
export function toCreateRequest(values: ProductFormValues) {
    return {
        name: values.name.trim(),
        description: values.description.trim(),
        price: Number(values.price),
        stockQuantity: Math.trunc(Number(values.stockQuantity)),
        brand: values.brand.trim(),
        weightGrams: Math.trunc(Number(values.weightGrams)),
        lengthMm: optionalNonNegativeInt(values.lengthMm),
        widthMm: optionalNonNegativeInt(values.widthMm),
        heightMm: optionalNonNegativeInt(values.heightMm),
        categoryId: values.categoryId.trim() ? Number(values.categoryId) : undefined,
        imageKey: values.imageKey.trim(),
    };
}
