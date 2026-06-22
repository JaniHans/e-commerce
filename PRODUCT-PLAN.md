# Product Catalog Plan (Project 1/3)

Status: planning (proposal — requires permission for DB schema + security changes)
Scope: `i-love-shopping (1/3)` product catalog testing points, `PROJECT.md` lines 159–169
Last updated: 2026-06-19

## Goal

Deliver the Project 1 product catalog so that a customer can browse, filter, sort, and view products with images, while keeping the change aligned with the existing database domain model and security configuration.

This plan covers exactly the following testing points from `PROJECT.md`:

```text
159  Product data model has all required fields:
     id, name, description, price, stock quantity, category, brand, images,
     weight/dimensions (metric AND imperial).
161  Products organized into categories with an intuitive browsing structure.
163  Faceted search by product attributes (price range, brand, category).
165  Sorting options for relevance, price, and rating.
167  Product images stored with proper file handling and basic serving.
169  Student can explain the testing approach (automated + manual).
```

Out of scope here (tracked elsewhere): auth/2FA (`2FA.md`), the full OpenAPI contract (`skills/openapi/API-PLAN.md`), cart/checkout/orders (Project 2), admin UI and CDN hardening (Project 3).

## Official References

Use these as implementation constraints:

- Spring Data JPA reference (Specifications, pagination, sorting): https://docs.spring.io/spring-data/jpa/reference/
- PostgreSQL full-text search: https://www.postgresql.org/docs/current/textsearch.html
- Spring Security authorize-requests reference: https://docs.spring.io/spring-security/reference/servlet/authorization/authorize-http-requests.html
- OWASP File Upload Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/File_Upload_Cheat_Sheet.html
- OWASP Mass Assignment Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Mass_Assignment_Cheat_Sheet.html
- AWS S3 presigned URLs: https://docs.aws.amazon.com/AmazonS3/latest/userguide/PresignedUrlUploadObject.html
- Repository skills to follow: `skills/java/java.md`, `skills/java/java-spring-boot.md`, `skills/security/security.md`, `skills/testing/testing.md`, `skills/openapi/API-PLAN.md`

## Current Implementation To Preserve / Reconcile

Reviewed source:

- `backend/src/main/java/backend/entity/Product.java`
- `backend/src/main/java/backend/entity/Category.java` and `backend/src/main/java/backend/enums/Category.java`
- `backend/src/main/java/backend/entity/Inventory.java`, `Dimension.java`, `Review.java`
- `backend/src/main/java/backend/dto/product/ProductDto.java` (empty)
- `backend/src/main/java/backend/repository/ProductRepository.java`
- `backend/src/main/resources/db/migration/V1__setup.sql` … `V10__migration_password_reset_token.sql`
- `backend/src/main/java/backend/config/SecurityConfig.java`
- `docker-compose.yml` (PostgreSQL 16, single Spring Boot backend; Docker-only prerequisite)

### Gap analysis vs. required testing points

| Req | Current state | Gap |
| --- | --- | --- |
| 159 fields | `Product` has id (`BigInteger`, IDENTITY), name, description, price, `stockQuantity`, brand, `weight` (int grams), embedded `Dimension`, `size`, timestamps. | No `images`. No working `category` link. `Dimension` only has `width`/`height` (no length/depth). No imperial representation. |
| 161 categories | `Category` entity has `@ManyToOne Product product` (category points to one product — backwards). A separate `enum Category { CANDLE, DECORATION }` also exists. | Cannot browse "all products in a category". Two conflicting category concepts. No hierarchy. |
| 163 faceted search | `ProductRepository` is an empty `JpaRepository`. | No filtering by price range / brand / category, no facet counts. |
| 165 sorting | None. | No relevance/price/rating sort. `rating` lives only on `Review`; no aggregate. |
| 167 images | None at all. | Need storage + serving design (this plan's focus). |
| 169 testing | Only auth tests + `ProductRepositoryContractTest`. | Need catalog unit/API/security tests + `TESTING-PLAN.md` entry. |

### Known existing issues to fix as part of this work

```text
Category.product (ManyToOne) models the relationship the wrong way around.
enum Category duplicates the Category entity concept.
Inventory.id has no generation strategy and Inventory.products is a concrete ArrayList.
ProductDto is empty; there is no read/response DTO, so entities risk leaking over the API.
SecurityConfig permits all methods on "/api/products" (a POST would currently be public).
```

## Image Storage Design (the core decision)

### Principle

```text
Do NOT store base64 image bytes in PostgreSQL.
Store image binary in S3-compatible object storage.
Store only a reference (object key) in the database.
Build the public URL from a configured base (CDN/bucket) at read time.
```

Rationale: keeps row size small and queries fast, avoids bloating backups/WAL, lets the bucket/CDN move without a data migration, and matches the Project 3 "CDN strategy for images" consideration in `PROJECT.md`.

### Storage backend: S3 in prod, MinIO in dev

To honour the "Docker is the only prerequisite" rule while still matching real AWS:

```text
Production / staging: AWS S3 (cheap tiers: S3 Standard, or S3 Standard-IA for cold images).
Local / review:       MinIO (S3-compatible) added as a service in docker-compose.
```

The application talks to both through the **AWS SDK for Java v2 (`software.amazon.awssdk:s3`)** using an overridable endpoint. Only the endpoint/credentials/bucket differ between environments, injected as env vars (Twelve-Factor, same pattern already used for DB/JWT/mail in `docker-compose.yml`).

### Key vs. URL — recommendation

The user asked to "store just the URL". Recommendation with trade-off stated:

```text
Store the object KEY (e.g. products/{productId}/{uuid}.webp) plus content_type/width/height.
Derive the URL as `${app.media.public-base-url}/${objectKey}` in the response DTO.
```

Why key over full URL: a stored absolute URL hard-codes the bucket/CDN host into every row, so switching CDN or bucket later forces a data migration. Storing the key keeps Project 3's CDN swap a config change. If you prefer the literal "URL in DB" approach, we store the full URL instead — this is **Decision D3** below.

### Upload flow (admin only)

Two viable patterns; recommendation first:

```text
Option A (recommended) — backend-proxied upload:
  Admin -> POST multipart to backend -> backend validates -> backend puts object to S3 -> backend writes product_image row.
  Pros: full server-side validation (magic bytes, size, type) before anything is stored; simplest to secure.

Option B — presigned PUT URL:
  Admin -> request presigned URL from backend -> browser PUTs directly to S3 -> backend confirms + writes row.
  Pros: backend never streams large bytes. Cons: validation must happen via bucket policy + post-upload check.
```

For a learning project Option A is recommended (Project 1 says "proper file handling and basic serving functionality").

### File-handling security (from `skills/security/security.md` + OWASP)

```text
Allow-list MIME + extension: image/jpeg, image/png, image/webp only (reject SVG to avoid stored XSS).
Validate magic bytes match the declared content type (not just the extension).
Enforce a max file size (e.g. 5 MB) and max images per product.
Generate random object keys server-side; never trust the client filename (prevents path traversal).
Set correct Content-Type on the stored object and X-Content-Type-Options: nosniff on serving.
Strip image metadata/EXIF where feasible.
Bucket objects must never be executable as server-side code.
```

### Serving

```text
Catalog images are public, non-sensitive -> serve read-only.
Dev: MinIO public read (or backend GET /api/products/{id}/images/{imageId} proxy).
Prod: CDN/bucket public read base URL in app.media.public-base-url (CDN hardening = Project 3).
```

## Proposed Database Schema Changes

> Permission needed: this changes the database domain model. Presented as a proposal per `AGENTS.md`.

Follow existing migration conventions (`Vxx__migration_*.sql`, `pk_*`, `fk_*`, `uc_*`). Next file would be `V11__migration_product_catalog.sql` (verify the latest version number before writing).

### 1. New `product_image` table

```text
product_image
  id            BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY
  product_id    NUMERIC(38,0) NOT NULL  -> FK product(id)
  object_key    VARCHAR(512)  NOT NULL   -- storage key, NOT base64
  alt_text      VARCHAR(255)             -- accessibility/SEO (Project 3)
  content_type  VARCHAR(100)  NOT NULL
  width_px      INTEGER
  height_px     INTEGER
  file_size     BIGINT
  is_primary    BOOLEAN NOT NULL DEFAULT false
  sort_order    INTEGER NOT NULL DEFAULT 0
  created_at    TIMESTAMP NOT NULL
  deleted_at    TIMESTAMP
  CONSTRAINT fk_product_image_product FOREIGN KEY (product_id) REFERENCES product(id)
index: idx_product_image_product_id (product_id)
```

### 2. Fix categories (Decision D1)

Replace the backwards `Category.product` relationship with a proper category that products belong to, with optional hierarchy for "intuitive browsing structure":

```text
product_category  (reuse existing table, change semantics)
  id          BIGINT IDENTITY PRIMARY KEY
  name        VARCHAR(255) NOT NULL
  slug        VARCHAR(255) NOT NULL UNIQUE   -- SEO-friendly browsing
  parent_id   BIGINT NULL -> FK product_category(id)   -- tree
  created_at  TIMESTAMP

product
  + category_id BIGINT NULL -> FK product_category(id)   -- product belongs to a category
  - remove the inverse Category.product mapping
```

Also retire `enum Category { CANDLE, DECORATION }` in favour of the table (seed those as rows), so there is a single source of truth.

### 3. Dimensions: store canonical metric, derive imperial (Decision D2)

Requirement 159 wants metric **and** imperial. Best practice is to store one canonical metric value and convert on read, to avoid drift:

```text
product (canonical metric)
  weight_grams   INTEGER        -- already 'weight'; rename for clarity
  length_mm      INTEGER        -- new (depth)
  width_mm       INTEGER        -- existing width
  height_mm      INTEGER        -- existing height
```

Imperial (oz/lb, inches) is computed in the service/DTO layer and returned alongside metric in the API response. No imperial columns stored. (Alternative: persist both — rejected to prevent inconsistency; this is Decision D2.)

### 4. Rating aggregate for sorting (Decision D4)

Sorting by rating against the live `review` table per request is expensive. Denormalize an aggregate on `product`, recomputed when reviews change:

```text
product
  + rating_avg    NUMERIC(2,1) NOT NULL DEFAULT 0
  + rating_count  INTEGER       NOT NULL DEFAULT 0
```

(Alternative for Project 1 simplicity: compute `AVG(rating)` via a join in the query. Faster to ship, slower at scale. This is Decision D4.)

### 5. Search support

Add a GIN full-text index for name/description (relevance + basic text search, testing point line 157):

```text
idx_product_fts ON product USING GIN (to_tsvector('english', name || ' ' || coalesce(description,'')))
supporting btree indexes: product(brand), product(category_id), product(price)
```

## Backend Components

```text
entity/      ProductImage (new); Product (add category, dimensions, rating aggregate, images list);
             Category (fix relationship); retire enums/Category.
dto/product/ ProductSummaryResponse, ProductDetailResponse, ProductImageResponse,
             ProductCreateRequest, ProductUpdateRequest, ProductSearchCriteria,
             FacetResponse, PageResponse<T>.   (replaces empty ProductDto)
repository/  ProductRepository (+ JpaSpecificationExecutor<Product>), ProductImageRepository,
             CategoryRepository.
service/     ProductQueryService (search/sort/facets), ProductCommandService (admin CRUD),
             ProductImageStorageService (S3/MinIO put/delete + URL build), DimensionConverter.
spec/        ProductSpecifications (price range, brand, category, text).
controller/  ProductController (public reads), AdminProductController (admin writes + image upload).
config/      MediaStorageProperties (bucket, endpoint, public-base-url, max-size, allowed-types).
```

Mapping is entity -> response DTO only (never expose entities directly; avoids mass-assignment, per OWASP reference).

## API Surface (aligns with `skills/openapi/API-PLAN.md`)

| Method | Path | Auth | Purpose |
| --- | --- | --- | --- |
| GET | `/api/products` | Public | List with pagination, text query, facet filters, sort. |
| GET | `/api/products/{id}` | Public | Product detail incl. image URLs + metric/imperial dims. |
| GET | `/api/products/facets` | Public | Facet values + counts for current filter (brand, category, price buckets). |
| GET | `/api/categories` | Public | Category tree for browsing. |
| GET | `/api/categories/{idOrSlug}/products` | Public | Products in a category. |
| POST | `/api/admin/products` | ADMIN | Create product. |
| PUT | `/api/admin/products/{id}` | ADMIN | Update product. |
| DELETE | `/api/admin/products/{id}` | ADMIN | Soft-delete product. |
| POST | `/api/admin/products/{id}/images` | ADMIN | Upload image (multipart). |
| DELETE | `/api/admin/products/{id}/images/{imageId}` | ADMIN | Remove image. |

Query params for `/api/products`: `q`, `brand`, `categoryId`, `minPrice`, `maxPrice`, `sort` (`relevance|price_asc|price_desc|rating`), `page`, `size`. All validated (allow-listed `sort` values, non-negative price, bounded page size).

## Security Configuration Fit

> Permission needed: this changes `SecurityConfig`. Proposal per `AGENTS.md`.

Current `SecurityConfig` lists `"/api/products"` under `permitAll()`, which also exposes any future POST on that path. Proposed change:

```text
Keep public, GET-focused: /api/products/**, /api/categories/**   (read-only catalog browsing)
Move all writes under the already-protected admin tree: /api/admin/products/**  (hasAuthority("ADMIN"))
Restrict the permitAll catalog matchers to GET only (HttpMethod.GET) so writes cannot slip in.
```

Other security alignment (`skills/security/security.md`):

```text
Validation: server-side allow-list validation on all query params and create/update payloads.
Queries: use JPA Specifications / parameterized queries only (no string-concatenated SQL) -> SQLi safe.
Uploads: MIME+magic-byte allow-list, size cap, random keys, no SVG (see Image Storage section).
Authorization: image upload/CRUD are ADMIN-only and verified at the service layer (no IDOR).
Errors: RFC 9457 ProblemDetail, no internal details leaked (consistent with API-PLAN.md).
Secrets: S3/MinIO credentials via env vars only, never hard-coded.
```

## Testing Plan (testing point 169; follows `skills/testing/testing.md`)

Integration-first, then unit, ~80% coverage target. Add a `TESTING-PLAN.md` entry.

```text
Unit:
  ProductDataModel  - field validation (required name/price/stock, non-negative price).
  DimensionConverter- metric->imperial conversion correctness (grams->oz/lb, mm->in).
  ProductSpecifications - each filter builds the expected predicate.
  Rating aggregate  - avg/count recompute on review add/remove.

API integration (@SpringBootTest + TestContainers PostgreSQL):
  GET /api/products pagination, sort by price/rating/relevance.
  Faceted filter by price range + brand + category (and facet counts).
  GET /api/products/{id} returns image URLs and both unit systems.
  Admin CRUD happy paths + 401/403 for non-admin.
  Image upload: valid jpeg/png/webp accepted; oversized/wrong-type/SVG rejected.
  Persistence: stored row holds object_key, NOT base64.

Security:
  Injection attempts in q/brand/sort params are safely handled (no SQLi, no error leak).
  Write endpoints reject anonymous and USER-role callers.
  Upload rejects spoofed content type (extension says png, bytes say something else).

Manual (periodic):
  End-to-end image upload via admin, confirm object lands in MinIO and renders from URL.
  Browse category tree and faceted filtering in the UI.
```

## Implementation Order

```text
1. Confirm decisions D1–D4 and the two permission asks (DB + SecurityConfig).
2. Add MinIO service to docker-compose + MediaStorageProperties + AWS SDK v2 dependency.
3. Migration V11: product_image, category fix, dimension columns, rating aggregate, indexes.
4. Update entities (Product, Category, new ProductImage); retire enum Category; seed categories.
5. Product response/request DTOs (replace empty ProductDto) + DimensionConverter.
6. ProductImageStorageService (S3/MinIO put/delete, URL build, validation).
7. ProductRepository + JpaSpecificationExecutor + ProductSpecifications (filters/sort).
8. ProductQueryService (search, sort, facet counts) + public ProductController.
9. ProductCommandService + AdminProductController (CRUD + image endpoints).
10. SecurityConfig: GET-only public catalog, writes under /api/admin/products/**.
11. Tests (unit -> API -> security); update TESTING-PLAN.md; ensure suite compiles before commit.
12. Update docs/api/openapi.yaml product paths from "planned" to implemented.
```

## Open Decisions (need your call before coding)

```text
D1 Category model: hierarchical category table with product.category_id (recommended)
   vs. flat single category. Also confirm retiring enum Category.
D2 Dimensions: store metric only + derive imperial on read (recommended)
   vs. persist both metric and imperial columns.
D3 Image reference: store object KEY + derive URL (recommended)
   vs. store full URL literally as you described.
D4 Rating sort: denormalized rating_avg/rating_count on product (recommended)
   vs. compute AVG via join per query.
D5 Upload flow: backend-proxied multipart (recommended) vs. presigned PUT URL.
```

## Permission Requests (per AGENTS.md)

```text
P1 Approve the database domain change (new table, category fix, dimension/rating columns,
   indexes) via migration V11.
P2 Approve the SecurityConfig change (public catalog reads GET-only; product writes and
   image upload under ADMIN-protected /api/admin/products/**).
```

## Completion Criteria

```text
Product model exposes id, name, description, price, stock, category, brand, images,
  weight/dimensions in BOTH metric and imperial.
Images live in S3/MinIO; DB stores only object keys (no base64); URLs derived at read time.
Customers can browse categories and faceted-filter by price range, brand, and category.
Listing supports sort by relevance, price, and rating.
All catalog writes and image uploads are ADMIN-only; reads are public GET-only.
Automated unit/API/security tests pass and TESTING-PLAN.md documents the approach.
```
