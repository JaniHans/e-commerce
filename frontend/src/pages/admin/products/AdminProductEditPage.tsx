/**
 * Admin edit-product page (PATCH /api/admin/products/{id}).
 *
 * Sends only changed fields so omitted properties remain unchanged on the server.
 */
import { useEffect, useState, type FormEvent } from "react";
import { Link, useNavigate, useParams } from "react-router";
import NavBar from "../../../components/NavBar.tsx";
import Footer from "../../../components/Footer.tsx";
import PageMeta from "../../../seo/PageMeta.tsx";
import { ROUTE_META } from "../../../seo/routeMeta.ts";
import { useAuth } from "../../../context/useAuth.ts";
import { productApi } from "../../../product/api.ts";
import {
    isProductError,
    type CategoryResponse,
    type ProductDetailResponse,
    type ProductPatchRequest,
} from "../../../product/types.ts";
import { ProductFormFields } from "./ProductFormFields.tsx";
import { EMPTY_PRODUCT_FORM, type ProductFormValues } from "./productForm.ts";

/**
 * Maps a loaded product detail into editable form strings.
 * imageKey is left empty because reads expose imageUrl, not the object key.
 */
function detailToForm(product: ProductDetailResponse): ProductFormValues {
    const metric = product.dimensions?.metric;
    return {
        name: product.name,
        description: product.description,
        price: String(product.price),
        stockQuantity: String(product.stockQuantity),
        brand: product.brand,
        weightGrams: metric?.weightGrams != null ? String(metric.weightGrams) : "",
        lengthMm: metric?.lengthMm != null ? String(metric.lengthMm) : "",
        widthMm: metric?.widthMm != null ? String(metric.widthMm) : "",
        heightMm: metric?.heightMm != null ? String(metric.heightMm) : "",
        categoryId: product.categoryId != null ? String(product.categoryId) : "",
        imageKey: "",
    };
}

function parseOptionalInt(raw: string): number | undefined {
    if (!raw.trim()) return undefined;
    const n = Number(raw);
    return Number.isFinite(n) ? Math.trunc(n) : undefined;
}

/**
 * Builds a PATCH body containing only fields that differ from the baseline snapshot.
 */
function buildPatch(
    baseline: ProductFormValues,
    current: ProductFormValues,
): ProductPatchRequest | null {
    const patch: ProductPatchRequest = {};

    if (current.name.trim() !== baseline.name.trim()) {
        patch.name = current.name.trim();
    }
    if (current.description.trim() !== baseline.description.trim()) {
        patch.description = current.description.trim();
    }
    if (current.price.trim() !== baseline.price.trim()) {
        const price = Number(current.price);
        if (!Number.isFinite(price) || price < 0) {
            return null;
        }
        patch.price = price;
    }
    if (current.stockQuantity.trim() !== baseline.stockQuantity.trim()) {
        const stock = Number(current.stockQuantity);
        if (!Number.isFinite(stock) || stock < 0 || !Number.isInteger(stock)) {
            return null;
        }
        patch.stockQuantity = Math.trunc(stock);
    }
    if (current.brand.trim() !== baseline.brand.trim()) {
        patch.brand = current.brand.trim();
    }
    if (current.weightGrams.trim() !== baseline.weightGrams.trim()) {
        const weight = Number(current.weightGrams);
        if (!Number.isFinite(weight) || weight < 0 || !Number.isInteger(weight)) {
            return null;
        }
        patch.weightGrams = Math.trunc(weight);
    }
    if (current.lengthMm.trim() !== baseline.lengthMm.trim()) {
        patch.lengthMm = parseOptionalInt(current.lengthMm);
    }
    if (current.widthMm.trim() !== baseline.widthMm.trim()) {
        patch.widthMm = parseOptionalInt(current.widthMm);
    }
    if (current.heightMm.trim() !== baseline.heightMm.trim()) {
        patch.heightMm = parseOptionalInt(current.heightMm);
    }
    if (current.categoryId.trim() !== baseline.categoryId.trim()) {
        patch.categoryId = current.categoryId.trim()
            ? Number(current.categoryId)
            : undefined;
    }
    if (current.imageKey.trim()) {
        patch.imageKey = current.imageKey.trim();
    }

    return patch;
}

/**
 * Renders the edit product form for ADMIN sessions.
 */
function AdminProductEditPage() {
    const { productId } = useParams<{ productId: string }>();
    const { authenticatedSession } = useAuth();
    const navigate = useNavigate();

    const [baseline, setBaseline] = useState<ProductFormValues>(EMPTY_PRODUCT_FORM);
    const [values, setValues] = useState<ProductFormValues>(EMPTY_PRODUCT_FORM);
    const [categories, setCategories] = useState<CategoryResponse[]>([]);
    const [currentImageUrl, setCurrentImageUrl] = useState<string | null>(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);
    const [success, setSuccess] = useState<string | null>(null);
    const [submitting, setSubmitting] = useState(false);

    useEffect(() => {
        let cancelled = false;

        async function load(): Promise<void> {
            if (!productId) {
                setError("Product not found");
                setLoading(false);
                return;
            }

            setLoading(true);
            const [detailResult, categoriesResult] = await Promise.all([
                productApi.getProduct(productId),
                productApi.listCategories(),
            ]);

            if (cancelled) {
                return;
            }

            if (!isProductError(categoriesResult)) {
                setCategories(categoriesResult);
            }

            if (isProductError(detailResult)) {
                setError(detailResult.message);
                setLoading(false);
                return;
            }

            const form = detailToForm(detailResult);
            setBaseline(form);
            setValues(form);
            setCurrentImageUrl(detailResult.imageUrl);
            setLoading(false);
        }

        void load();
        return () => {
            cancelled = true;
        };
    }, [productId]);

    async function handleSubmit(event: FormEvent): Promise<void> {
        event.preventDefault();
        const accessToken = authenticatedSession?.accessToken;
        if (!accessToken || !productId) {
            navigate("/login");
            return;
        }

        const patch = buildPatch(baseline, values);
        if (patch === null) {
            setError("Check numeric fields: price, stock, weight, and dimensions must be ≥ 0.");
            return;
        }

        if (Object.keys(patch).length === 0) {
            setError("No changes to save.");
            return;
        }

        setSubmitting(true);
        setError(null);
        setSuccess(null);
        const result = await productApi.patchProduct(accessToken, productId, patch);
        setSubmitting(false);

        if (isProductError(result)) {
            setError(result.message);
            return;
        }

        const form = detailToForm(result);
        // Preserve an empty imageKey baseline so a blank field does not re-send imageKey.
        form.imageKey = "";
        setBaseline(form);
        setValues(form);
        setCurrentImageUrl(result.imageUrl);
        setSuccess("Product updated.");
    }

    return (
        <div className="min-h-screen bg-[#fffaf0] text-stone-900">
            <PageMeta title={ROUTE_META.adminProductEdit.title} description={ROUTE_META.adminProductEdit.description} />
            <NavBar />
            <main className="mx-auto max-w-3xl px-4 py-10 sm:px-6 lg:px-8">
                <Link
                    to="/admin/products"
                    className="text-sm font-semibold text-amber-800 underline-offset-2 hover:underline"
                >
                    ← Back to products
                </Link>
                <h1 className="mt-4 text-2xl font-semibold text-stone-950">Edit product</h1>
                <p className="mt-1 text-sm text-stone-600">
                    Maps to <code className="text-xs">PATCH /api/admin/products/{productId}</code>. Only
                    changed fields are sent.
                </p>

                {loading ? (
                    <p className="mt-8 text-sm text-stone-600">Loading product…</p>
                ) : (
                    <form
                        onSubmit={(event) => void handleSubmit(event)}
                        className="mt-8 space-y-6 rounded-md border border-amber-100 bg-white p-6 shadow-sm"
                    >
                        {error && (
                            <div className="rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
                                {error}
                            </div>
                        )}
                        {success && (
                            <div className="rounded-md border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800">
                                {success}
                            </div>
                        )}

                        {currentImageUrl && (
                            <div className="rounded-md border border-amber-100 bg-[#fffdf7] p-3 text-xs text-stone-600">
                                Current image URL:{" "}
                                <a
                                    href={currentImageUrl}
                                    target="_blank"
                                    rel="noreferrer"
                                    className="break-all font-medium text-amber-800 underline-offset-2 hover:underline"
                                >
                                    {currentImageUrl}
                                </a>
                                . Leave image key empty to keep the existing image.
                            </div>
                        )}

                        <ProductFormFields
                            values={values}
                            categories={categories}
                            onChange={setValues}
                            requireImageKey={false}
                        />

                        <div className="flex flex-wrap gap-3">
                            <button
                                type="submit"
                                disabled={submitting}
                                className="rounded-md bg-stone-900 px-5 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700 disabled:cursor-not-allowed disabled:opacity-60"
                            >
                                {submitting ? "Saving…" : "Save changes"}
                            </button>
                            <Link
                                to={`/product/${productId}`}
                                className="rounded-md border border-amber-200 bg-white px-5 py-2.5 text-sm font-semibold text-stone-800 transition hover:bg-amber-50"
                            >
                                View public page
                            </Link>
                        </div>
                    </form>
                )}
            </main>
            <Footer />
        </div>
    );
}

export default AdminProductEditPage;
