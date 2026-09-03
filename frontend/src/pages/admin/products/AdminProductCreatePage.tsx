/**
 * Admin create-product page (POST /api/admin/products).
 */
import { useEffect, useState, type FormEvent } from "react";
import { Link, useNavigate } from "react-router";
import NavBar from "../../../components/NavBar.tsx";
import Footer from "../../../components/Footer.tsx";
import PageMeta from "../../../seo/PageMeta.tsx";
import { ROUTE_META } from "../../../seo/routeMeta.ts";
import { useAuth } from "../../../context/useAuth.ts";
import { productApi } from "../../../product/api.ts";
import { isProductError, productIdString, type CategoryResponse } from "../../../product/types.ts";
import { ProductFormFields } from "./ProductFormFields.tsx";
import {
    EMPTY_PRODUCT_FORM,
    toCreateRequest,
    validateCreateForm,
    type ProductFormValues,
} from "./productForm.ts";

/**
 * Renders the create product form for ADMIN sessions.
 */
function AdminProductCreatePage() {
    const { authenticatedSession } = useAuth();
    const navigate = useNavigate();
    const [values, setValues] = useState<ProductFormValues>(EMPTY_PRODUCT_FORM);
    const [categories, setCategories] = useState<CategoryResponse[]>([]);
    const [error, setError] = useState<string | null>(null);
    const [submitting, setSubmitting] = useState(false);

    useEffect(() => {
        let cancelled = false;
        async function loadCategories(): Promise<void> {
            const result = await productApi.listCategories();
            if (cancelled || isProductError(result)) {
                return;
            }
            setCategories(result);
        }
        void loadCategories();
        return () => {
            cancelled = true;
        };
    }, []);

    async function handleSubmit(event: FormEvent): Promise<void> {
        event.preventDefault();
        const accessToken = authenticatedSession?.accessToken;
        if (!accessToken) {
            navigate("/login");
            return;
        }

        const validationError = validateCreateForm(values);
        if (validationError) {
            setError(validationError);
            return;
        }

        setSubmitting(true);
        setError(null);
        const result = await productApi.createProduct(accessToken, toCreateRequest(values));
        setSubmitting(false);

        if (isProductError(result)) {
            setError(result.message);
            return;
        }

        navigate(`/admin/products/${productIdString(result.id)}/edit`);
    }

    return (
        <div className="min-h-screen bg-[#fffaf0] text-stone-900">
            <PageMeta title={ROUTE_META.adminProductCreate.title} description={ROUTE_META.adminProductCreate.description} />
            <NavBar />
            <main className="mx-auto max-w-3xl px-4 py-10 sm:px-6 lg:px-8">
                <Link
                    to="/admin/products"
                    className="text-sm font-semibold text-amber-800 underline-offset-2 hover:underline"
                >
                    ← Back to products
                </Link>
                <h1 className="mt-4 text-2xl font-semibold text-stone-950">Create product</h1>
                <p className="mt-1 text-sm text-stone-600">
                    Maps to <code className="text-xs">POST /api/admin/products</code>. Upload the image to
                    S3 first, then paste the object key below.
                </p>

                <form
                    onSubmit={(event) => void handleSubmit(event)}
                    className="mt-8 space-y-6 rounded-md border border-amber-100 bg-white p-6 shadow-sm"
                >
                    {error && (
                        <div className="rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
                            {error}
                        </div>
                    )}

                    <ProductFormFields
                        values={values}
                        categories={categories}
                        onChange={setValues}
                        requireImageKey
                    />

                    <div className="flex flex-wrap gap-3">
                        <button
                            type="submit"
                            disabled={submitting}
                            className="rounded-md bg-stone-900 px-5 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700 disabled:cursor-not-allowed disabled:opacity-60"
                        >
                            {submitting ? "Creating…" : "Create product"}
                        </button>
                        <Link
                            to="/admin/products"
                            className="rounded-md border border-amber-200 bg-white px-5 py-2.5 text-sm font-semibold text-stone-800 transition hover:bg-amber-50"
                        >
                            Cancel
                        </Link>
                    </div>
                </form>
            </main>
            <Footer />
        </div>
    );
}

export default AdminProductCreatePage;
