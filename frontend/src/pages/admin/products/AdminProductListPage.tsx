/**
 * Admin product list with create, CSV bulk upload, and soft-delete actions.
 */
import { useEffect, useRef, useState, type ChangeEvent } from "react";
import { Link, useNavigate } from "react-router";
import NavBar from "../../../components/NavBar.tsx";
import Footer from "../../../components/Footer.tsx";
import { useAuth } from "../../../context/useAuth.ts";
import { productApi } from "../../../product/api.ts";
import { isCsvParseFailure, parseProductCsv } from "../../../product/csvProductParser.ts";
import {
    isProductError,
    productIdString,
    type ProductSummaryResponse,
} from "../../../product/types.ts";

/**
 * Lists catalog products for admin management.
 */
function AdminProductListPage() {
    const { authenticatedSession } = useAuth();
    const navigate = useNavigate();
    const fileInputRef = useRef<HTMLInputElement>(null);
    const [products, setProducts] = useState<ProductSummaryResponse[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);
    const [successMessage, setSuccessMessage] = useState<string | null>(null);
    const [deletingId, setDeletingId] = useState<string | null>(null);
    const [uploadingCsv, setUploadingCsv] = useState(false);

    async function loadProducts(): Promise<void> {
        setLoading(true);
        setError(null);
        const result = await productApi.listProducts({ page: 0, size: 50, sort: "relevance" });
        if (isProductError(result)) {
            setError(result.message);
            setProducts([]);
        } else {
            setProducts(result.content);
        }
        setLoading(false);
    }

    useEffect(() => {
        void loadProducts();
    }, []);

    async function handleDelete(product: ProductSummaryResponse): Promise<void> {
        const accessToken = authenticatedSession?.accessToken;
        if (!accessToken) {
            navigate("/login");
            return;
        }

        const id = productIdString(product.id);
        const confirmed = window.confirm(
            `Soft-delete "${product.name}"? It will disappear from the public catalog.`,
        );
        if (!confirmed) {
            return;
        }

        setDeletingId(id);
        const result = await productApi.deleteProduct(accessToken, id);
        setDeletingId(null);

        if (isProductError(result)) {
            setError(result.message);
            return;
        }

        await loadProducts();
    }

    function openCsvPicker(): void {
        fileInputRef.current?.click();
    }

    async function handleCsvSelected(event: ChangeEvent<HTMLInputElement>): Promise<void> {
        const file = event.target.files?.[0];
        // Allow re-selecting the same file later.
        event.target.value = "";
        if (!file) {
            return;
        }

        const accessToken = authenticatedSession?.accessToken;
        if (!accessToken) {
            navigate("/login");
            return;
        }

        setError(null);
        setSuccessMessage(null);

        let csvText: string;
        try {
            csvText = await file.text();
        } catch {
            setError("Could not read the selected CSV file.");
            return;
        }

        const parsed = parseProductCsv(csvText);
        if (isCsvParseFailure(parsed)) {
            setError(parsed.errors.join(" "));
            return;
        }

        const confirmed = window.confirm(
            `Create ${parsed.products.length} product${parsed.products.length === 1 ? "" : "s"}? ` +
                "The whole batch fails if any row is invalid.",
        );
        if (!confirmed) {
            return;
        }

        setUploadingCsv(true);
        setLoading(true);
        // Keep loading visible for at least 3s so bulk create has time to settle.
        const [result] = await Promise.all([
            productApi.bulkCreateProducts(accessToken, parsed),
            new Promise<void>((resolve) => {
                window.setTimeout(resolve, 3000);
            }),
        ]);
        setUploadingCsv(false);

        if (isProductError(result)) {
            setError(
                `${result.message} No products were created (batch is all-or-nothing).`,
            );
            setLoading(false);
            return;
        }

        setSuccessMessage(`Created ${result.created} product${result.created === 1 ? "" : "s"}.`);
        await loadProducts();
    }

    return (
        <div className="min-h-screen bg-[#fffaf0] text-stone-900">
            <NavBar />
            <main className="mx-auto max-w-7xl px-4 py-10 sm:px-6 lg:px-8">
                <div className="flex flex-wrap items-center justify-between gap-4">
                    <div>
                        <p className="text-sm font-semibold uppercase tracking-[0.18em] text-amber-700">
                            Admin
                        </p>
                        <h1 className="mt-1 text-2xl font-semibold text-stone-950">Products</h1>
                        <p className="mt-1 text-sm text-stone-600">
                            Create, edit, and soft-delete catalog products.
                        </p>
                    </div>
                    <div className="flex flex-wrap gap-3">
                        <Link
                            to="/admin"
                            className="rounded-md border border-amber-200 bg-white px-4 py-2 text-sm font-semibold text-stone-800 transition hover:bg-amber-50"
                        >
                            Admin home
                        </Link>
                        <button
                            type="button"
                            disabled={uploadingCsv}
                            onClick={openCsvPicker}
                            className="rounded-md border border-amber-200 bg-white px-4 py-2 text-sm font-semibold text-stone-800 transition hover:bg-amber-50 disabled:cursor-not-allowed disabled:opacity-60"
                        >
                            {uploadingCsv ? "Uploading…" : "Upload CSV"}
                        </button>
                        <input
                            ref={fileInputRef}
                            type="file"
                            accept=".csv,text/csv"
                            className="hidden"
                            onChange={(event) => void handleCsvSelected(event)}
                        />
                        <Link
                            to="/admin/products/new"
                            className="rounded-md bg-stone-900 px-4 py-2 text-sm font-semibold text-white shadow-sm transition hover:bg-stone-700"
                        >
                            Create product
                        </Link>
                    </div>
                </div>

                {error && (
                    <div className="mt-6 rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
                        {error}
                    </div>
                )}

                {successMessage && (
                    <div className="mt-6 rounded-md border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-900">
                        {successMessage}
                    </div>
                )}

                <div className="mt-8 overflow-hidden rounded-md border border-amber-100 bg-white shadow-sm">
                    {loading ? (
                        <p className="px-5 py-8 text-sm text-stone-600">
                            {uploadingCsv ? "Uploading CSV and refreshing…" : "Loading products…"}
                        </p>
                    ) : products.length === 0 ? (
                        <p className="px-5 py-8 text-sm text-stone-600">No products yet. Create the first one.</p>
                    ) : (
                        <table className="min-w-full divide-y divide-amber-100 text-left text-sm">
                            <thead className="bg-[#fffdf7] text-xs uppercase tracking-wide text-stone-500">
                                <tr>
                                    <th className="px-4 py-3 font-semibold">Name</th>
                                    <th className="px-4 py-3 font-semibold">Brand</th>
                                    <th className="px-4 py-3 font-semibold">Price</th>
                                    <th className="px-4 py-3 font-semibold">Category</th>
                                    <th className="px-4 py-3 font-semibold">Actions</th>
                                </tr>
                            </thead>
                            <tbody className="divide-y divide-amber-50">
                                {products.map((product) => {
                                    const id = productIdString(product.id);
                                    return (
                                        <tr key={id} className="align-middle">
                                            <td className="px-4 py-3 font-medium text-stone-900">
                                                {product.name}
                                            </td>
                                            <td className="px-4 py-3 text-stone-600">{product.brand}</td>
                                            <td className="px-4 py-3 text-stone-600">
                                                {new Intl.NumberFormat("en-US", {
                                                    style: "currency",
                                                    currency: "EUR",
                                                }).format(product.price)}
                                            </td>
                                            <td className="px-4 py-3 text-stone-600">
                                                {product.categoryName ?? "—"}
                                            </td>
                                            <td className="px-4 py-3">
                                                <div className="flex flex-wrap gap-2">
                                                    <Link
                                                        to={`/admin/products/${id}/edit`}
                                                        className="rounded-md border border-amber-200 bg-white px-3 py-1.5 text-xs font-semibold text-stone-800 transition hover:bg-amber-50"
                                                    >
                                                        Edit
                                                    </Link>
                                                    <button
                                                        type="button"
                                                        disabled={deletingId === id}
                                                        onClick={() => void handleDelete(product)}
                                                        className="rounded-md border border-red-200 bg-white px-3 py-1.5 text-xs font-semibold text-red-700 transition hover:bg-red-50 disabled:cursor-not-allowed disabled:opacity-60"
                                                    >
                                                        {deletingId === id ? "Deleting…" : "Soft delete"}
                                                    </button>
                                                </div>
                                            </td>
                                        </tr>
                                    );
                                })}
                            </tbody>
                        </table>
                    )}
                </div>
            </main>
            <Footer />
        </div>
    );
}

export default AdminProductListPage;
