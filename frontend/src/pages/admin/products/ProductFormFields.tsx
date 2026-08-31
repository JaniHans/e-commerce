/**
 * Shared admin product form fields mapped to ProductCreateRequest / ProductPatchRequest.
 */
import type { CategoryResponse } from "../../../product/types.ts";
import type { ProductFormValues } from "./productForm.ts";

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
