/**
 * Client-side CSV parser for ADMIN bulk product create.
 *
 * Maps header columns named after ProductCreateRequest fields into a
 * BulkProductRequest body. Final validation still belongs to the backend.
 *
 * Example CSV:
 * name,description,price,stockQuantity,brand,weightGrams,lengthMm,widthMm,heightMm,categoryId,imageKey
 * "Tea Mug","Ceramic mug",12.50,100,HomeBrand,350,90,80,95,1,products/tea-mug.jpg
 */

import type { BulkProductRequest, ProductCreateRequest } from "./types.ts";

const REQUIRED_HEADERS = [
    "name",
    "description",
    "price",
    "stockQuantity",
    "brand",
    "weightGrams",
    "imageKey",
] as const;

const OPTIONAL_HEADERS = [
    "lengthMm",
    "widthMm",
    "heightMm",
    "categoryId",
] as const;

const ALL_HEADERS = [...REQUIRED_HEADERS, ...OPTIONAL_HEADERS] as const;

export type CsvParseSuccess = BulkProductRequest;

export type CsvParseFailure = {
    errors: string[];
};

export type CsvParseResult = CsvParseSuccess | CsvParseFailure;

/**
 * Type guard for CSV parse failures.
 */
export function isCsvParseFailure(result: CsvParseResult): result is CsvParseFailure {
    return "errors" in result;
}

/**
 * Parses a CSV string into ProductCreateRequest rows for POST /admin/products/bulk.
 *
 * @param csvText - Raw CSV contents (header row + data rows)
 * @returns Parsed products or row/header validation errors
 */
export function parseProductCsv(csvText: string): CsvParseResult {
    const rows = parseCsvRows(csvText);
    if (rows.length === 0) {
        return { errors: ["CSV is empty."] };
    }

    const headerRow = rows[0].map((cell) => cell.trim());
    const headerIndex = buildHeaderIndex(headerRow);
    if ("errors" in headerIndex) {
        return headerIndex;
    }

    if (rows.length < 2) {
        return { errors: ["CSV has a header but no product rows."] };
    }

    const products: ProductCreateRequest[] = [];
    const errors: string[] = [];

    for (let i = 1; i < rows.length; i++) {
        const lineNumber = i + 1;
        const cells = rows[i];
        if (isBlankRow(cells)) {
            continue;
        }

        const rowResult = mapRowToProduct(cells, headerIndex, lineNumber);
        if ("error" in rowResult) {
            errors.push(rowResult.error);
        } else {
            products.push(rowResult.product);
        }
    }

    if (errors.length > 0) {
        return { errors };
    }
    if (products.length === 0) {
        return { errors: ["CSV has no product rows after skipping blanks."] };
    }

    return { products };
}

type HeaderIndex = Record<(typeof ALL_HEADERS)[number], number>;

function buildHeaderIndex(headerRow: string[]): HeaderIndex | CsvParseFailure {
    const index: Partial<HeaderIndex> = {};
    const seen = new Set<string>();
    const errors: string[] = [];

    for (let i = 0; i < headerRow.length; i++) {
        const name = headerRow[i];
        if (!name) {
            continue;
        }
        if (!(ALL_HEADERS as readonly string[]).includes(name)) {
            errors.push(`Unknown CSV column "${name}".`);
            continue;
        }
        if (seen.has(name)) {
            errors.push(`Duplicate CSV column "${name}".`);
            continue;
        }
        seen.add(name);
        index[name as (typeof ALL_HEADERS)[number]] = i;
    }

    for (const required of REQUIRED_HEADERS) {
        if (index[required] === undefined) {
            errors.push(`Missing required CSV column "${required}".`);
        }
    }

    if (errors.length > 0) {
        return { errors };
    }

    return index as HeaderIndex;
}

function mapRowToProduct(
    cells: string[],
    headerIndex: HeaderIndex,
    lineNumber: number,
): { product: ProductCreateRequest } | { error: string } {
    const get = (header: (typeof ALL_HEADERS)[number]): string => {
        const idx = headerIndex[header];
        if (idx === undefined) {
            return "";
        }
        return (cells[idx] ?? "").trim();
    };

    const name = get("name");
    if (!name || name.length > 255) {
        return { error: `Row ${lineNumber}: name is required (max 255 characters).` };
    }

    const description = get("description");
    if (!description || description.length > 2000) {
        return { error: `Row ${lineNumber}: description is required (max 2000 characters).` };
    }

    const priceRaw = get("price");
    const price = Number(priceRaw);
    if (!priceRaw || !Number.isFinite(price) || price < 0) {
        return { error: `Row ${lineNumber}: price must be a number ≥ 0.` };
    }

    const stockRaw = get("stockQuantity");
    const stockQuantity = Number(stockRaw);
    if (
        !stockRaw ||
        !Number.isFinite(stockQuantity) ||
        stockQuantity < 0 ||
        !Number.isInteger(stockQuantity)
    ) {
        return { error: `Row ${lineNumber}: stockQuantity must be an integer ≥ 0.` };
    }

    const brand = get("brand");
    if (!brand || brand.length > 255) {
        return { error: `Row ${lineNumber}: brand is required (max 255 characters).` };
    }

    const weightRaw = get("weightGrams");
    const weightGrams = Number(weightRaw);
    if (
        !weightRaw ||
        !Number.isFinite(weightGrams) ||
        weightGrams < 0 ||
        !Number.isInteger(weightGrams)
    ) {
        return { error: `Row ${lineNumber}: weightGrams must be an integer ≥ 0.` };
    }

    const imageKey = get("imageKey");
    if (!imageKey || imageKey.length > 512) {
        return { error: `Row ${lineNumber}: imageKey is required (max 512 characters).` };
    }

    const product: ProductCreateRequest = {
        name,
        description,
        price,
        stockQuantity,
        brand,
        weightGrams,
        imageKey,
    };

    const lengthMm = optionalNonNegativeInt(get("lengthMm"), lineNumber, "lengthMm");
    if (typeof lengthMm === "object") {
        return lengthMm;
    }
    if (lengthMm !== undefined) {
        product.lengthMm = lengthMm;
    }

    const widthMm = optionalNonNegativeInt(get("widthMm"), lineNumber, "widthMm");
    if (typeof widthMm === "object") {
        return widthMm;
    }
    if (widthMm !== undefined) {
        product.widthMm = widthMm;
    }

    const heightMm = optionalNonNegativeInt(get("heightMm"), lineNumber, "heightMm");
    if (typeof heightMm === "object") {
        return heightMm;
    }
    if (heightMm !== undefined) {
        product.heightMm = heightMm;
    }

    const categoryId = optionalNonNegativeInt(get("categoryId"), lineNumber, "categoryId");
    if (typeof categoryId === "object") {
        return categoryId;
    }
    if (categoryId !== undefined) {
        product.categoryId = categoryId;
    }

    return { product };
}

/**
 * Parses optional integer fields; empty → undefined (omit from JSON).
 */
function optionalNonNegativeInt(
    raw: string,
    lineNumber: number,
    field: string,
): number | undefined | { error: string } {
    if (!raw) {
        return undefined;
    }
    const n = Number(raw);
    if (!Number.isFinite(n) || n < 0 || !Number.isInteger(n)) {
        return { error: `Row ${lineNumber}: ${field} must be an integer ≥ 0 when provided.` };
    }
    return n;
}

function isBlankRow(cells: string[]): boolean {
    return cells.every((cell) => cell.trim() === "");
}

/**
 * Minimal RFC-style CSV splitter supporting quoted fields and "" escapes.
 */
function parseCsvRows(csvText: string): string[][] {
    const normalized = csvText.replace(/^\uFEFF/, "").replace(/\r\n/g, "\n").replace(/\r/g, "\n");
    const rows: string[][] = [];
    let row: string[] = [];
    let cell = "";
    let inQuotes = false;

    for (let i = 0; i < normalized.length; i++) {
        const ch = normalized[i];
        const next = normalized[i + 1];

        if (inQuotes) {
            if (ch === '"' && next === '"') {
                cell += '"';
                i += 1;
            } else if (ch === '"') {
                inQuotes = false;
            } else {
                cell += ch;
            }
            continue;
        }

        if (ch === '"') {
            inQuotes = true;
        } else if (ch === ",") {
            row.push(cell);
            cell = "";
        } else if (ch === "\n") {
            row.push(cell);
            rows.push(row);
            row = [];
            cell = "";
        } else {
            cell += ch;
        }
    }

    if (inQuotes) {
        // Unclosed quote — still flush remaining content as a cell/row so callers
        // can surface a validation error on the incomplete product fields.
        row.push(cell);
        rows.push(row);
        return rows;
    }

    if (cell.length > 0 || row.length > 0) {
        row.push(cell);
        rows.push(row);
    }

    return rows;
}
