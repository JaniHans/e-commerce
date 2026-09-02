/**
 * Product catalog API client.
 *
 * Wraps the shared axios httpClient for public catalog reads and ADMIN write
 * operations documented in docs/api/openapi.yaml / PRODUCT.md.
 */
import axios, { type AxiosResponse } from "axios";
import { httpClient } from "../axios/httpClient.ts";
import type { ErrorResponse } from "../auth/types.ts";
import type {
    BulkProductMutationResult,
    BulkProductRequest,
    BulkProductResponse,
    CategoryCreateRequest,
    CategoryListResult,
    CategoryMutationResult,
    CategoryResponse,
    FacetResponse,
    ProductCreateRequest,
    ProductDeleteResult,
    ProductDetailResponse,
    ProductDetailResult,
    ProductFacetsResult,
    ProductListParams,
    ProductListResult,
    ProductSummariesResult,
    ProductMutationResult,
    ProductPatchRequest,
    ProductSummaryPageResponse,
    ProductSummaryResponse,
    ProductSuggestionsResponse,
    ProductSuggestionsResult,
} from "./types.ts";
import { productIdString } from "./types.ts";

const MAX_PAGE_SIZE = 50;

/**
 * Builds an Authorization header for admin product endpoints.
 */
function bearer(accessToken: string): { headers: { Authorization: string } } {
    return { headers: { Authorization: `Bearer ${accessToken}` } };
}

/**
 * Builds query params for list/facet endpoints, omitting empty values and clamping size.
 */
function toQueryParams(params: ProductListParams = {}): Record<string, string | number> {
    const query: Record<string, string | number> = {};
    if (params.q?.trim()) {
        query.q = params.q.trim();
    }
    if (params.brand?.trim()) {
        query.brand = params.brand.trim();
    }
    if (params.categoryId !== undefined && params.categoryId !== null) {
        query.categoryId = params.categoryId;
    }
    if (params.minPrice !== undefined && params.minPrice !== null) {
        query.minPrice = params.minPrice;
    }
    if (params.maxPrice !== undefined && params.maxPrice !== null) {
        query.maxPrice = params.maxPrice;
    }
    if (params.sort) {
        query.sort = params.sort;
    }
    if (params.page !== undefined) {
        query.page = Math.max(0, params.page);
    }
    if (params.size !== undefined) {
        query.size = Math.min(MAX_PAGE_SIZE, Math.max(1, params.size));
    }
    return query;
}

/**
 * Type-safe client for public catalog and admin product endpoints.
 */
class ProductApi {
    private async handleResponse<TResponse, TResult>(
        call: Promise<AxiosResponse<TResponse>>,
        onSuccess: (data: TResponse) => TResult,
        fallbackTitle: string,
    ): Promise<TResult | ErrorResponse> {
        try {
            const { data } = await call;
            return onSuccess(data);
        } catch (error) {
            return this.toErrorResponse(error, fallbackTitle);
        }
    }

    private toErrorResponse(error: unknown, fallbackTitle: string): ErrorResponse {
        if (axios.isAxiosError(error) && error.response) {
            const problem = error.response.data as { title?: string; detail?: string };
            return {
                success: false,
                code: error.response.status,
                title: problem?.title ?? fallbackTitle,
                message: problem?.detail ?? "The server could not process the request",
                kind: "error",
            };
        }
        return {
            success: false,
            title: "Bad Gateway",
            code: 502,
            message: "The server returned an incomplete request",
            kind: "error",
        };
    }

    /**
     * Lists products with optional search, facets filters, sort, and pagination.
     */
    async listProducts(params: ProductListParams = {}): Promise<ProductListResult> {
        return this.handleResponse<ProductSummaryPageResponse, ProductSummaryPageResponse>(
            httpClient.get("/products", { params: toQueryParams(params) }),
            (data) => data,
            "Could not load products",
        );
    }

    /**
     * Returns facet counts for brands and categories under the current filters.
     */
    async getFacets(params: Omit<ProductListParams, "sort" | "page" | "size"> = {}): Promise<ProductFacetsResult> {
        return this.handleResponse<FacetResponse, FacetResponse>(
            httpClient.get("/products/facets", { params: toQueryParams(params) }),
            (data) => data,
            "Could not load facets",
        );
    }

    /**
     * Loads featured in-stock products for the home page.
     */
    async getFeatured(): Promise<ProductSummariesResult> {
        return this.handleResponse<ProductSummaryResponse[], ProductSummaryResponse[]>(
            httpClient.get("/products/featured"),
            (data) => data,
            "Could not load featured products",
        );
    }

    /**
     * Loads typeahead matches for product and category names.
     */
    async getSuggestions(q: string): Promise<ProductSuggestionsResult> {
        return this.handleResponse<ProductSuggestionsResponse, ProductSuggestionsResponse>(
            httpClient.get("/products/suggestions", { params: { q } }),
            (data) => data,
            "Could not load suggestions",
        );
    }

    /**
     * Loads same-category related products for a product detail page.
     */
    async getRelated(productId: string | number): Promise<ProductSummariesResult> {
        return this.handleResponse<ProductSummaryResponse[], ProductSummaryResponse[]>(
            httpClient.get(`/products/${productIdString(productId)}/related`),
            (data) => data,
            "Could not load related products",
        );
    }

    /**
     * Loads a single product by id.
     */
    async getProduct(productId: string | number): Promise<ProductDetailResult> {
        return this.handleResponse<ProductDetailResponse, ProductDetailResponse>(
            httpClient.get(`/products/${productIdString(productId)}`),
            (data) => data,
            "Could not load product",
        );
    }

    /**
     * Lists all categories (flat list).
     */
    async listCategories(): Promise<CategoryListResult> {
        return this.handleResponse<CategoryResponse[], CategoryResponse[]>(
            httpClient.get("/categories"),
            (data) => data,
            "Could not load categories",
        );
    }

    /**
     * Creates a category (ADMIN). The only writable field is the name.
     */
    async createCategory(accessToken: string, body: CategoryCreateRequest): Promise<CategoryMutationResult> {
        return this.handleResponse<CategoryResponse, CategoryResponse>(
            httpClient.post("/admin/categories", body, bearer(accessToken)),
            (data) => data,
            "Could not create category",
        );
    }

    /**
     * Creates a product (ADMIN).
     */
    async createProduct(accessToken: string, body: ProductCreateRequest): Promise<ProductMutationResult> {
        return this.handleResponse<ProductDetailResponse, ProductDetailResponse>(
            httpClient.post("/admin/products", body, bearer(accessToken)),
            (data) => data,
            "Could not create product",
        );
    }

    /**
     * Creates many products in one transactional batch (ADMIN).
     *
     * On any validation or domain failure the server rejects the entire batch;
     * callers must not assume partial success.
     */
    async bulkCreateProducts(
        accessToken: string,
        body: BulkProductRequest,
    ): Promise<BulkProductMutationResult> {
        return this.handleResponse<BulkProductResponse, BulkProductResponse>(
            httpClient.post("/admin/products/bulk", body, bearer(accessToken)),
            (data) => data,
            "Could not bulk-create products",
        );
    }

    /**
     * Partially updates a product (ADMIN).
     */
    async patchProduct(
        accessToken: string,
        productId: string | number,
        body: ProductPatchRequest,
    ): Promise<ProductMutationResult> {
        return this.handleResponse<ProductDetailResponse, ProductDetailResponse>(
            httpClient.patch(`/admin/products/${productIdString(productId)}`, body, bearer(accessToken)),
            (data) => data,
            "Could not update product",
        );
    }

    /**
     * Soft-deletes a product (ADMIN).
     */
    async deleteProduct(accessToken: string, productId: string | number): Promise<ProductDeleteResult> {
        return this.handleResponse<void, { success: true; kind: "deleted" }>(
            httpClient.delete(`/admin/products/${productIdString(productId)}`, bearer(accessToken)),
            () => ({ success: true, kind: "deleted" }),
            "Could not delete product",
        );
    }
}

export const productApi = new ProductApi();
