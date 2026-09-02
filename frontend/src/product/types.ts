/**
 * Product catalog types aligned with docs/api/openapi.yaml and PRODUCT.md.
 *
 * Product ids may arrive as JSON numbers (Jackson BigInteger default) or strings
 * (OpenAPI contract); callers should normalize with {@link productIdString}.
 */

import type { ErrorResponse } from "../auth/types.ts";

export type ProductSort = "relevance" | "price_asc" | "price_desc" | "rating";

export const PRODUCT_SORT_VALUES: readonly ProductSort[] = [
    "relevance",
    "price_asc",
    "price_desc",
    "rating",
] as const;

/** Jackson may serialize BigInteger ids as numbers; OpenAPI documents strings. */
export type ProductId = string | number;

export type ProductSummaryResponse = {
    id: ProductId;
    name: string;
    price: number;
    brand: string;
    categoryId: number | null;
    categoryName: string | null;
    ratingAvg: number;
    ratingCount: number;
    imageUrl: string | null;
    inStock: boolean;
    descriptionExcerpt: string | null;
    imageVariants?: Record<string, string>;
};

export type MetricDimensionsDto = {
    weightGrams?: number | null;
    lengthMm?: number | null;
    widthMm?: number | null;
    heightMm?: number | null;
};

export type ImperialDimensionsDto = {
    weightOz?: number | null;
    lengthIn?: number | null;
    widthIn?: number | null;
    heightIn?: number | null;
};

export type DimensionsDto = {
    metric?: MetricDimensionsDto | null;
    imperial?: ImperialDimensionsDto | null;
};

export type ProductDetailResponse = {
    id: ProductId;
    name: string;
    description: string;
    price: number;
    stockQuantity: number;
    brand: string;
    categoryId: number | null;
    categoryName: string | null;
    ratingAvg: number;
    ratingCount: number;
    dimensions: DimensionsDto;
    imageUrl: string | null;
    imageVariants?: Record<string, string>;
};

export type PageResponse<T> = {
    content: T[];
    page: number;
    size: number;
    totalElements: number;
    totalPages: number;
};

export type ProductSummaryPageResponse = PageResponse<ProductSummaryResponse>;

export type FacetValueResponse = {
    value: string;
    count: number;
};

export type FacetResponse = {
    brands: FacetValueResponse[];
    categories: FacetValueResponse[];
};

export type CategoryResponse = {
    id: number;
    name: string;
};

export type CategoryCreateRequest = {
    name: string;
};

export type ProductListParams = {
    q?: string;
    brand?: string;
    categoryId?: number;
    minPrice?: number;
    maxPrice?: number;
    sort?: ProductSort;
    page?: number;
    size?: number;
};

export type ProductCreateRequest = {
    name: string;
    description: string;
    price: number;
    stockQuantity: number;
    brand: string;
    weightGrams: number;
    lengthMm?: number;
    widthMm?: number;
    heightMm?: number;
    categoryId?: number;
    imageKey: string;
};

export type ProductPatchRequest = {
    name?: string;
    description?: string;
    price?: number;
    stockQuantity?: number;
    brand?: string;
    weightGrams?: number;
    lengthMm?: number;
    widthMm?: number;
    heightMm?: number;
    categoryId?: number;
    imageKey?: string;
};

/** ADMIN bulk create body — mirrors BulkProductRequest (at least one product). */
export type BulkProductRequest = {
    products: ProductCreateRequest[];
};

/** ADMIN bulk create success payload — mirrors BulkProductResponse (all-or-nothing). */
export type BulkProductResponse = {
    created: number;
    products: ProductDetailResponse[];
};

export type ProductSuggestionsResponse = {
    products: ProductNameSuggestionResponse[];
    categories: CategoryNameSuggestionResponse[];
};

export type ProductNameSuggestionResponse = {
    id: ProductId;
    name: string;
};

export type CategoryNameSuggestionResponse = {
    id: number;
    name: string;
};

export type ProductSuggestionsResult = ProductSuggestionsResponse | ErrorResponse;
export type ProductListResult = ProductSummaryPageResponse | ErrorResponse;
export type ProductSummariesResult = ProductSummaryResponse[] | ErrorResponse;
export type ProductFacetsResult = FacetResponse | ErrorResponse;
export type ProductDetailResult = ProductDetailResponse | ErrorResponse;
export type CategoryListResult = CategoryResponse[] | ErrorResponse;
export type CategoryMutationResult = CategoryResponse | ErrorResponse;
export type ProductMutationResult = ProductDetailResponse | ErrorResponse;
export type BulkProductMutationResult = BulkProductResponse | ErrorResponse;
export type ProductDeleteResult = { success: true; kind: "deleted" } | ErrorResponse;

/**
 * Normalizes a product id for path segments and comparisons.
 */
export function productIdString(id: ProductId): string {
    return String(id);
}

/**
 * Type guard for auth-style ErrorResponse results from the product API client.
 */
export function isProductError<T>(result: T | ErrorResponse): result is ErrorResponse {
    return (
        typeof result === "object" &&
        result !== null &&
        "kind" in result &&
        (result as { kind?: string }).kind === "error"
    );
}
