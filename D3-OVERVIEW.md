# D3 Overview — Object Key vs URL

This document explains **Decision D3** for the product catalog image storage model.

## Three concepts

| Concept | What it is | Example |
|---------|------------|---------|
| **Bucket** | Container in S3/MinIO | `i-love-shopping-media` |
| **Object key** | Path to the file inside the bucket | `products/42/a3f8c2.webp` |
| **Public URL** | Address the browser uses to load the image | `http://localhost:9000/i-love-shopping-media/products/42/a3f8c2.webp` |

S3 APIs (`PutObject`, `GetObject`, `DeleteObject`) always identify objects by **bucket + key**, not by a full URL.

## What we store where

```text
PostgreSQL (product_image)          Application config (.env)           API JSON response
──────────────────────────          ─────────────────────────           ───────────────────
object_key:                         app.media.public-base-url:          imageUrl:
  products/42/a3f8c2.webp             http://localhost:9000/.../bucket     http://localhost:9000/.../products/42/a3f8c2.webp
                                    (prod: https://cdn.example.com)       (built by backend at read time)
```

- **Database** stores *what* the image is (`object_key`)
- **Environment** stores *where* images are hosted (`public-base-url`)
- **API** returns a ready-to-use `imageUrl` for the frontend

## Upload flow (D5 — backend-proxied POST)

```mermaid
sequenceDiagram
  participant Admin
  participant BE as Backend
  participant S3 as MinIO_S3
  participant PG as PostgreSQL

  Admin->>BE: POST /api/admin/products/{id}/images (multipart)
  BE->>BE: Validate MIME, magic bytes, size
  BE->>BE: Generate object_key products/{id}/{uuid}.webp
  BE->>S3: PutObject(bucket, key, bytes)
  BE->>PG: INSERT product_image (object_key only)
  BE-->>Admin: ProductImageResponse with imageUrl
```

## Read flow

```mermaid
sequenceDiagram
  participant FE as Frontend
  participant BE as Backend
  participant PG as PostgreSQL

  FE->>BE: GET /api/products/{id}
  BE->>PG: SELECT product + product_image rows
  BE->>BE: imageUrl = publicBaseUrl + objectKey
  BE-->>FE: ProductDetailResponse with images[].imageUrl
  FE->>FE: img src={imageUrl}
```

The frontend never needs to know the raw `object_key`.

## Why not store the full URL in the database?

Same product, different environments:

```text
Dev:   http://localhost:9000/bucket/products/42/x.webp
Prod:  https://cdn.shop.com/products/42/x.webp
       ─────────────────────────────────────────────
       object_key is the SAME in both: products/42/x.webp
```

If you store the dev URL in PostgreSQL, production either breaks or requires a data migration.

Storing only the key means switching MinIO → AWS S3 → CDN is a **configuration change**, not a database migration.

## Local development setup

1. Start MinIO: `docker compose up -d minio`
2. Configure env (see `.env.example`):
   - `APP_MEDIA_ENDPOINT`
   - `APP_MEDIA_BUCKET`
   - `APP_MEDIA_PUBLIC_BASE_URL`
   - `APP_MEDIA_ACCESS_KEY` / `APP_MEDIA_SECRET_KEY`
3. Dev seed (`app.seed.enabled=true`) uploads placeholder objects and writes `product_image` rows with matching keys.

## Security notes

- Only `image/jpeg`, `image/png`, `image/webp` (no SVG)
- Magic-byte validation before upload
- Max file size enforced (default 5 MB)
- Server generates `object_key` — client filename is never trusted
- Upload endpoints are **ADMIN-only** under `/api/admin/products/**`

## Related decisions

- **D3:** `object_key` in DB, URL in response DTO
- **D5:** Backend-proxied multipart POST for admin upload
- **S3 setup:** [S3-PRODUCT-IMAGES-SETUP.md](S3-PRODUCT-IMAGES-SETUP.md)
