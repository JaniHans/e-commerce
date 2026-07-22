# D3 Overview — Object Key vs URL

This document explains **Decision D3** for the product catalog image storage model.

## Three concepts

| Concept | What it is | Example |
|---------|------------|---------|
| **Bucket** | Container in AWS S3 | `amzn-s3-i-love-shopping-1` |
| **Object key** | Path to the file inside the bucket | `candles/ball_bubble.jpg` |
| **Public URL** | Address the browser uses to load the image | `https://amzn-s3-i-love-shopping-1.s3.eu-north-1.amazonaws.com/candles/ball_bubble.jpg` |

S3 APIs (`PutObject`, `GetObject`, `DeleteObject`) always identify objects by **bucket + key**, not by a full URL.

## What we store where

```text
PostgreSQL (product.image_object_key)   Application config (.env)           API JSON response
──────────────────────────────────────   ─────────────────────────           ───────────────────
image_object_key:                        app.media.public-base-url:          imageUrl:
  candles/ball_bubble.jpg                 https://bucket.s3.eu-north-1...     https://bucket.s3.eu-north-1.../candles/ball_bubble.jpg
                                       (prod: https://cdn.example.com)       (built by backend at read time)
```

- **Database** stores *what* the image is (`image_object_key` on the product row)
- **Environment** stores *where* images are hosted (`public-base-url`)
- **API** returns a ready-to-use `imageUrl` for the frontend

Each product has **one image**. There is no separate `product_image` table or gallery.

## Admin create flow

```mermaid
sequenceDiagram
  participant Admin
  participant BE as Backend
  participant PG as PostgreSQL

  Admin->>BE: POST /api/admin/products (JSON incl. imageKey)
  BE->>PG: INSERT product incl. image_object_key
  BE->>BE: imageUrl = publicBaseUrl + imageKey
  BE-->>Admin: ProductDetailResponse with imageUrl
```

Bulk import uses `POST /api/admin/products/bulk` with the same `ProductCreateRequest` shape per item.

Partial updates use `PATCH /api/admin/products/{id}`; `imageKey` is optional.

Upload image files to S3 **before** creating the product (console, CLI, or your own pipeline). The backend stores the key and builds the public URL at read time.

## Read flow

```mermaid
sequenceDiagram
  participant FE as Frontend
  participant BE as Backend
  participant PG as PostgreSQL

  FE->>BE: GET /api/products/{id}
  BE->>PG: SELECT product
  BE->>BE: imageUrl = publicBaseUrl + imageObjectKey
  BE-->>FE: ProductDetailResponse with imageUrl
  FE->>FE: img src={imageUrl} alt={description}
```

The frontend never needs to know the raw `object_key`.

## Why not store the full URL in the database?

Same product, different environments:

```text
Staging: https://bucket.s3.eu-north-1.amazonaws.com/candles/x.jpg
Prod:    https://cdn.shop.com/candles/x.jpg
         ─────────────────────────────────────────────
         object_key is the SAME in both: candles/x.jpg
```

If you store the staging URL in PostgreSQL, production either breaks or requires a data migration.

Storing only the key means switching S3 bucket or CDN is a **configuration change**, not a database migration.

## Local development setup

1. Configure AWS S3 env vars in `.env` and `backend/.env` (see `.env.example`):
   - `APP_MEDIA_ENDPOINT`
   - `APP_MEDIA_BUCKET`
   - `APP_MEDIA_PUBLIC_BASE_URL`
   - `APP_MEDIA_ACCESS_KEY` / `APP_MEDIA_SECRET_KEY`
   - `APP_MEDIA_REGION` / `APP_MEDIA_PATH_STYLE`
2. Upload product images to the S3 bucket (console or CLI).
3. Create catalog data through admin API (`POST /api/admin/products` or bulk).

## Security notes

- Store only S3 object keys in PostgreSQL, never full public URLs
- Admin write endpoints are **ADMIN-only** under `/api/admin/products/**`
- Use `<img alt={description}>` (or `name`) on the frontend; no separate alt-text column

## Related decisions

- **D3:** `image_object_key` in DB, `imageUrl` in response DTO
- **S3 setup:** [S3-PRODUCT-IMAGES-SETUP.md](S3-PRODUCT-IMAGES-SETUP.md)
