# Product Catalog Architecture

This document is the single source of truth for how the product catalog is designed in the backend and how the frontend should integrate with it. It replaces the legacy planning notes in `D3-OVERVIEW.md` and `PRODUCT-PLAN.md`.

**Related documents**

- API contract: [`docs/api/openapi.yaml`](../api/openapi.yaml)
- Database overview: [`docs/architecture/DATABASE.md`](DATABASE.md) (note: the catalog section in DATABASE.md may lag behind migrations V14/V16; this document reflects the current schema)
- Environment: `.env.example` (`APP_MEDIA_PUBLIC_BASE_URL`, optional `APP_MEDIA_S3_*` for variant writes)

---

## Scope

Project 1/3 delivers a browsable product catalog with:

- Full-text search, faceted filtering, and sorting
- Category browsing (flat list with optional parent hierarchy)
- Product detail with metric and imperial dimensions
- One original image per product (S3 object key stored in PostgreSQL); thumb and card
  variants are derived objects in the same bucket, not a second table
- Admin-only create, bulk create, partial update, and soft delete

Out of scope here: cart, checkout, orders (Project 2), admin UI polish and CDN hardening (Project 3).

---

## High-level architecture

```mermaid
flowchart TB
  subgraph public [Public GET - permitAll]
    FE[Frontend]
    PC[ProductController]
    CC[CategoryController]
  end
  subgraph admin [Admin writes - ADMIN JWT]
    AdminUI[Admin UI]
    APC[AdminProductController]
    PCS[ProductCommandService]
  end
  subgraph storage [Storage]
    PG[(PostgreSQL product.image_object_key)]
    S3[(S3 bucket)]
  end
  FE -->|GET /api/products| PC
  FE -->|GET /api/categories| CC
  AdminUI -->|POST PATCH DELETE /api/admin/products| APC
  APC --> PCS
  PCS --> PG
  PC -->|buildPublicUrl| PG
  AdminUI -.->|upload image first| S3
  PCS -->|stores imageKey only| PG
```

### Backend layers

```text
Controller
  ProductController          → ProductQueryService
  CategoryController         → ProductQueryService
  AdminProductController     → ProductCommandService

Service
  ProductQueryService        → ProductRepository + ProductSpecifications
  ProductCommandService      → ProductRepository, CategoryRepository, ProductImageVariantService
  ProductMapper              → DimensionConverter, ProductImageStorageService
  DimensionConverter         → metric storage, imperial derivation
  ProductImageStorageService → APP_MEDIA_PUBLIC_BASE_URL + object key → imageUrl; variant URLs from key convention
  ProductImageVariantService → Thumbnailator thumb/card objects (optional S3 write)
```

---

## Data model

### `product` table

| Column | Type | Notes |
|--------|------|-------|
| `id` | `NUMERIC` (BigInteger) | Sequence `product_id_seq` |
| `name` | `VARCHAR` | Required |
| `description` | `TEXT` | Required |
| `price` | `NUMERIC` | Non-negative |
| `stock_quantity` | `BIGINT` | Non-negative |
| `brand` | `VARCHAR` | Required |
| `weight_grams` | `INTEGER` | Canonical weight (metric) |
| `length_mm`, `width_mm`, `height_mm` | `INTEGER` | Embedded dimensions (nullable) |
| `category_id` | `BIGINT` | FK → `product_category`, nullable |
| `rating_avg` | `NUMERIC(2,1)` | Denormalized aggregate, default 0 |
| `rating_count` | `INTEGER` | Denormalized count, default 0 |
| `image_object_key` | `VARCHAR(512)` | S3 object key, not a full URL |
| `created_at`, `updated_at`, `deleted_at` | `TIMESTAMP` | Soft delete via `deleted_at` |

JPA entity: `backend.entity.Product`

### `product_category` table

| Column | Type | Notes |
|--------|------|-------|
| `id` | `BIGINT` | Identity |
| `name` | `VARCHAR` | Unique |
| `parent_id` | `BIGINT` | Self-referential FK, nullable (tree) |
| `created_at` | `TIMESTAMP` | |

Relationship: **many products → one category** (`Product.category` is `@ManyToOne`).

JPA entity: `backend.entity.Category` (table name `product_category`).

### Dimensions (Decision D2)

Only metric values are persisted. Imperial units are computed at read time by `DimensionConverter`:

- Grams → ounces
- Millimeters → inches

API responses expose both via `DimensionsDto { metric, imperial }`.

### Rating aggregate (Decision D4)

`rating_avg` and `rating_count` are stored on the product row for efficient sort-by-rating. They are recomputed when reviews change (future work when review endpoints exist).

### Single image per product (V16 migration)

Earlier design used a separate `product_image` table. Migration `V16__product_single_image.sql` moved to **one original image per product**:

- Column `product.image_object_key` holds the S3 key of the original (`full`)
- Table `product_image` was dropped
- No gallery, no separate image CRUD endpoints
- Thumb and card files live in the same bucket under a key convention (see Decision D3). V30 stays unused — variants are not a table.

---

## Image storage (Decision D3)

### Three concepts

| Concept | What it is | Example |
|---------|------------|---------|
| **Bucket** | Container in AWS S3 | `amzn-s3-i-love-shopping-1` |
| **Object key** | Path inside the bucket | `candles/ball_bubble.jpg` |
| **Public URL** | Browser address | `https://bucket.s3.eu-north-1.amazonaws.com/candles/ball_bubble.jpg` |

### What is stored where

```text
PostgreSQL (product.image_object_key)   Application config (.env)           API JSON response
──────────────────────────────────────   ─────────────────────────           ───────────────────
image_object_key:                        APP_MEDIA_PUBLIC_BASE_URL:          imageUrl:
  candles/ball_bubble.jpg                 https://bucket.s3.eu-north-1...     https://bucket.s3.../candles/ball_bubble.jpg
                                       (prod: https://cdn.example.com)       (built by backend at read time)
```

- **Database** stores *what* the image is (`image_object_key`)
- **Environment** stores *where* images are hosted (`APP_MEDIA_PUBLIC_BASE_URL` → `app.media.public-base-url`)
- **API read responses** return a ready-to-use `imageUrl` (the original) and an `imageVariants` map
- **Admin write payloads** accept `imageKey` (the object key), never a full URL

### Size variants (still Decision D3, no extra table)

Variants are **separate objects** in the same bucket, not CSS `width` on the original. A 320px client must download fewer bytes than a 1440px client.

Key convention (suffixes are configuration, not code literals):

```text
candles/ball_bubble.jpg        → full  (stored image_object_key; imageUrl)
candles/ball_bubble-thumb.jpg  → thumb (cart, compact previews)
candles/ball_bubble-card.jpg   → card  (PLP / home / related)
```

Read mapping is string concatenation via `ProductImageStorageService.buildVariantUrls`. Write path (`ProductImageVariantService`) downloads the public original, resizes with Thumbnailator (aspect ratio kept), and `PutObject`s thumb and card. The same key is overwritten on regenerate.

If S3 write is not configured (`APP_MEDIA_S3_BUCKET` / `APP_MEDIA_S3_REGION` empty), the app still starts; generation and the startup backfill are no-ops. `imageUrl` never changes meaning. Failed generation does not roll back the product row; the map still exposes convention URLs so the browser can fall back to `src={imageUrl}`.

Startup `ApplicationRunner` backfill: for each active product with an `image_object_key`, skip when the thumb object already exists, otherwise generate. Safe on an empty database.

### Why object key, not full URL?

Same product, different environments:

```text
Staging: https://bucket.s3.eu-north-1.amazonaws.com/candles/x.jpg
Prod:    https://cdn.shop.com/candles/x.jpg
         ─────────────────────────────────────────────
         object_key is the SAME in both: candles/x.jpg
```

Switching bucket or CDN is a **configuration change**, not a database migration.

### Upload flow

The backend does **not** accept multipart file uploads. Images must exist in S3 **before** calling the admin API (AWS console, CLI, or your own pipeline).

```mermaid
sequenceDiagram
  participant Admin
  participant S3 as S3
  participant BE as Backend
  participant PG as PostgreSQL

  Admin->>S3: PutObject (upload image)
  Admin->>BE: POST /api/admin/products (JSON incl. imageKey)
  BE->>PG: INSERT product incl. image_object_key
  BE->>BE: generate thumb/card objects (best-effort, after commit)
  BE->>BE: imageUrl = publicBaseUrl + imageKey
  BE-->>Admin: ProductDetailResponse with imageUrl and imageVariants
```

### Read flow

```mermaid
sequenceDiagram
  participant FE as Frontend
  participant BE as Backend
  participant PG as PostgreSQL

  FE->>BE: GET /api/products/{id}
  BE->>PG: SELECT product WHERE deleted_at IS NULL
  BE->>BE: imageUrl = publicBaseUrl + imageObjectKey
  BE->>BE: imageVariants from key convention
  BE-->>FE: ProductDetailResponse with imageUrl and imageVariants
  FE->>FE: img src={imageUrl} srcSet from imageVariants
```

The frontend never needs the raw object key for display.

---

## Public read API (frontend guide)

All catalog read endpoints are **public** (`GET` only, no JWT required).

### List and search products

`GET /api/products`

| Query param | Type | Default | Description |
|-------------|------|---------|-------------|
| `q` | string | — | Full-text search (name, description) |
| `brand` | string | — | Exact brand filter |
| `categoryId` | long | — | Category filter |
| `minPrice` | decimal | — | Minimum price |
| `maxPrice` | decimal | — | Maximum price |
| `sort` | string | `relevance` | See sort values below |
| `page` | int | `0` | Zero-based page index |
| `size` | int | `20` | Page size (max **50**, clamped by backend) |

**Sort values:** `relevance` | `price_asc` | `price_desc` | `rating`

Invalid sort value → `400 Bad Request`.

**Response:** `PageResponse<ProductSummaryResponse>`

```json
{
  "content": [ { "id": "1001", "name": "...", "price": 19.99, "brand": "...", "categoryId": 1, "categoryName": "Candles", "ratingAvg": 4.5, "ratingCount": 12, "imageUrl": "https://...", "imageVariants": { "full": "https://...", "thumb": "https://...", "card": "https://..." } } ],
  "page": 0,
  "size": 20,
  "totalElements": 42,
  "totalPages": 3
}
```

`categoryId` and `categoryName` are `null` when no category is assigned. `imageUrl` is `null` and `imageVariants` is empty when no image key is stored.

### Facet counts

`GET /api/products/facets`

Same filter params as list (`q`, `brand`, `categoryId`, `minPrice`, `maxPrice`), no pagination.

**Response:** `{ brands: [{ value, count }], categories: [{ value, count }] }`

Use facet counts to populate filter UI; re-fetch when filters change.

### Product detail

`GET /api/products/{productId}`

**Response:** `ProductDetailResponse` with full description, stock, dimensions (metric + imperial), `imageUrl`, and `imageVariants`.

Product IDs are BigInteger values serialized as numeric strings (e.g. `"1001"`).

### Categories

`GET /api/categories`

**Response:** `CategoryResponse[]` — `{ id, name, parentId }`. Build a tree in the frontend from `parentId` if needed.

`GET /api/categories/{categoryId}/products`

Same pagination and sort as `GET /api/products`, scoped to one category.

---

## Admin write API

All admin product endpoints require a JWT with **`ADMIN`** authority.

Send: `Authorization: Bearer <accessToken>`

Security is enforced in `SecurityConfig`: `/api/admin/**` → `hasAuthority("ADMIN")`. Public catalog paths allow only `GET`.

### Create one product

`POST /api/admin/products`

**Request body:** `ProductCreateRequest`

| Field | Required | Notes |
|-------|----------|-------|
| `name` | yes | max 255 |
| `description` | yes | max 2000 |
| `price` | yes | ≥ 0 |
| `stockQuantity` | yes | ≥ 0 |
| `brand` | yes | max 255 |
| `weightGrams` | yes | ≥ 0 |
| `lengthMm`, `widthMm`, `heightMm` | no | ≥ 0 if sent |
| `categoryId` | no | Must exist if sent |
| `imageKey` | yes | S3 object key; image must already exist in bucket |

**Response:** `201 Created` with `ProductDetailResponse` and `Location: /api/products/{id}`.

### Bulk create

`POST /api/admin/products/bulk`

**Request body:** `{ "products": [ ProductCreateRequest, ... ] }` (min 1 item)

**Response:** `201 Created` with `{ "created": N, "products": [ ProductDetailResponse, ... ] }`

**Transaction behavior:** The entire batch runs in one `@Transactional` scope. Bean validation runs before any insert. If any category lookup fails, the whole batch rolls back.

### Partial update

`PATCH /api/admin/products/{productId}`

**Request body:** `ProductPatchRequest` — all fields optional.

| Behavior | Detail |
|----------|--------|
| Omitted fields | Left unchanged |
| Dimensions | If any of `lengthMm`, `widthMm`, `heightMm` is sent, merged with existing values |
| `imageKey` | Optional; updates `image_object_key` |
| `categoryId` | Must exist if sent |

**Response:** `200 OK` with updated `ProductDetailResponse`.

Soft-deleted products return `404`.

### Soft delete

`DELETE /api/admin/products/{productId}`

Sets `deleted_at` timestamp. Row remains in PostgreSQL. Product disappears from all public queries (`ProductSpecifications.notDeleted()`).

**Response:** `204 No Content`

---

## Security summary

| Path pattern | Method | Auth |
|--------------|--------|------|
| `/api/products/**` | GET | Public |
| `/api/categories/**` | GET | Public |
| `/api/admin/products/**` | POST, PATCH, DELETE | `ADMIN` JWT |
| `/api/auth/**` (login, register, etc.) | POST | Public (see OpenAPI) |
| `/api/account/2fa/**` | * | `USER` or `ADMIN` JWT |

Admin writes are **not** exposed on public product paths. Catalog `permitAll` is restricted to `HttpMethod.GET` only.

**Image security**

- Store only S3 object keys in PostgreSQL, never full public URLs
- Upload validation is your responsibility when putting objects in S3 (type, size) — the backend only stores the key string
- Frontend: use `<img alt={name}>` for accessibility; no separate alt-text column

---

## Frontend integration checklist

- [x] Use OpenAPI types/schemas from [`docs/api/openapi.yaml`](../api/openapi.yaml) as the contract
- [x] Product list: wire filters (`q`, `brand`, `categoryId`, price range) to `GET /api/products` and facet counts to `GET /api/products/facets`
- [x] Pagination: read `totalPages` / `totalElements` from `PageResponse`; clamp `size` ≤ 50
- [x] Product cards and detail: render `imageUrl` as `src` fallback; when `imageVariants` is present, set `srcset`/`sizes`. Keep the CSS-gradient placeholder when `imageUrl` is null
- [x] Category nav: fetch `GET /api/categories` (flat `{ id, name }`; backend does not expose `parentId`)
- [x] Sort dropdown: only send allow-listed values; handle 400 on invalid sort
- [x] Admin forms: collect `imageKey` after S3 upload; map form fields to `ProductCreateRequest` / `ProductPatchRequest`
- [x] Admin API calls: attach `Authorization: Bearer` header with admin JWT
- [x] **CORS:** Backend CORS allows `GET`, `POST`, `PUT`, `PATCH`, `DELETE`, `OPTIONS` for allowed origins (`localhost:5173` / `5174`).

---

## Local development setup

1. Set `APP_MEDIA_PUBLIC_BASE_URL` in `.env` (see `.env.example`).
2. Optional: set `APP_MEDIA_S3_BUCKET` and `APP_MEDIA_S3_REGION` (and AWS credentials) so admin writes and the startup backfill can PutObject thumb/card variants. Without them the API still serves `imageUrl` and convention `imageVariants` URLs.
3. Upload product images to your S3 bucket (console or CLI).
4. Seed categories if needed (direct DB or future admin category API).
5. Create products via admin API:
   - Single: `POST /api/admin/products`
   - Batch: `POST /api/admin/products/bulk`
6. Verify public reads: `GET /api/products`, `GET /api/products/{id}`.

---

## Schema history (migrations)

| Migration | Change |
|-----------|--------|
| `V14__migration_product_catalog.sql` | Category fix, dimensions, rating aggregate, FTS index, initial `product_image` table |
| `V15__migration_product_id_sequence.sql` | Product ID sequence |
| `V16__product_single_image.sql` | Single `image_object_key` on product; drop `product_image` |

---

## API quick reference

| Method | Path | Auth | Purpose |
|--------|------|------|---------|
| GET | `/api/products` | Public | Search, filter, sort, paginate |
| GET | `/api/products/facets` | Public | Facet counts for filters |
| GET | `/api/products/{id}` | Public | Product detail |
| GET | `/api/categories` | Public | List categories |
| GET | `/api/categories/{id}/products` | Public | Products in category |
| POST | `/api/admin/products` | ADMIN | Create product |
| POST | `/api/admin/products/bulk` | ADMIN | Bulk create |
| PATCH | `/api/admin/products/{id}` | ADMIN | Partial update |
| DELETE | `/api/admin/products/{id}` | ADMIN | Soft delete |

Full request/response schemas: [`docs/api/openapi.yaml`](../api/openapi.yaml).
