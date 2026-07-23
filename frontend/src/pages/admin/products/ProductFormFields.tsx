/**
 * Shared admin product form fields mapped to ProductCreateRequest / ProductPatchRequest.
 */
import type { CategoryResponse } from "../../../product/types.ts";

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

type ProductFormFieldsProps = {
    values: ProductFormValues;
    categories: CategoryResponse[];
    onChange: (next: ProductFormValues) => void;
    requireImageKey: boolean;
};

/**
 * Renders the shared product create/edit field grid.
 */
export function ProductFormFields({
    values,
    categories,
    onChange,
    requireImageKey,
}: ProductFormFieldsProps) {
    function update(partial: Partial<ProductFormValues>): void {
        onChange({ ...values, ...partial });
    }

    const fieldClass =
        "mt-1.5 w-full rounded-md border border-amber-200 bg-[#fffdf7] px-3 py-2 text-sm text-stone-800 outline-none focus:border-amber-400 focus:ring-2 focus:ring-amber-500/30";

    return (
        <div className="grid gap-4 sm:grid-cols-2">
            <label className="block text-sm text-stone-700 sm:col-span-2">
                <span className="font-semibold">Name *</span>
                <input
                    type="text"
                    maxLength={255}
                    value={values.name}
                    onChange={(e) => update({ name: e.target.value })}
                    className={fieldClass}
                    required
                />
            </label>

            <label className="block text-sm text-stone-700 sm:col-span-2">
                <span className="font-semibold">Description *</span>
                <textarea
                    maxLength={2000}
                    rows={4}
                    value={values.description}
                    onChange={(e) => update({ description: e.target.value })}
                    className={fieldClass}
                    required
                />
            </label>

            <label className="block text-sm text-stone-700">
                <span className="font-semibold">Price *</span>
                <input
                    type="number"
                    min={0}
                    step="0.01"
                    value={values.price}
                    onChange={(e) => update({ price: e.target.value })}
                    className={fieldClass}
                    required
                />
            </label>

            <label className="block text-sm text-stone-700">
                <span className="font-semibold">Stock quantity *</span>
                <input
                    type="number"
                    min={0}
                    step={1}
                    value={values.stockQuantity}
                    onChange={(e) => update({ stockQuantity: e.target.value })}
                    className={fieldClass}
                    required
                />
            </label>

            <label className="block text-sm text-stone-700">
                <span className="font-semibold">Brand *</span>
                <input
                    type="text"
                    maxLength={255}
                    value={values.brand}
                    onChange={(e) => update({ brand: e.target.value })}
                    className={fieldClass}
                    required
                />
            </label>

            <label className="block text-sm text-stone-700">
                <span className="font-semibold">Weight (grams) *</span>
                <input
                    type="number"
                    min={0}
                    step={1}
                    value={values.weightGrams}
                    onChange={(e) => update({ weightGrams: e.target.value })}
                    className={fieldClass}
                    required
                />
            </label>

            <label className="block text-sm text-stone-700">
                <span className="font-semibold">Length (mm)</span>
                <input
                    type="number"
                    min={0}
                    step={1}
                    value={values.lengthMm}
                    onChange={(e) => update({ lengthMm: e.target.value })}
                    className={fieldClass}
                />
            </label>

            <label className="block text-sm text-stone-700">
                <span className="font-semibold">Width (mm)</span>
                <input
                    type="number"
                    min={0}
                    step={1}
                    value={values.widthMm}
                    onChange={(e) => update({ widthMm: e.target.value })}
                    className={fieldClass}
                />
            </label>

            <label className="block text-sm text-stone-700">
                <span className="font-semibold">Height (mm)</span>
                <input
                    type="number"
                    min={0}
                    step={1}
                    value={values.heightMm}
                    onChange={(e) => update({ heightMm: e.target.value })}
                    className={fieldClass}
                />
            </label>

            <label className="block text-sm text-stone-700">
                <span className="font-semibold">Category</span>
                <select
                    value={values.categoryId}
                    onChange={(e) => update({ categoryId: e.target.value })}
                    className={fieldClass}
                >
                    <option value="">No category</option>
                    {categories.map((category) => (
                        <option key={category.id} value={String(category.id)}>
                            {category.name}
                        </option>
                    ))}
                </select>
            </label>

            <label className="block text-sm text-stone-700 sm:col-span-2">
                <span className="font-semibold">
                    Image key {requireImageKey ? "*" : "(optional)"}
                </span>
                <input
                    type="text"
                    maxLength={512}
                    value={values.imageKey}
                    onChange={(e) => update({ imageKey: e.target.value })}
                    placeholder="candles/example.jpg"
                    className={fieldClass}
                    required={requireImageKey}
                />
                <span className="mt-1 block text-xs text-stone-500">
                    S3 object key only (not a full URL). Upload the image to the bucket before saving.
                </span>
            </label>
        </div>
    );
}
