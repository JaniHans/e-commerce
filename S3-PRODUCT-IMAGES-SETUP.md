# S3 Product Images Setup

This guide explains how to configure Amazon S3 for product listing images and how that setup connects to the admin product API.

Official references:

- Amazon S3 getting started: https://docs.aws.amazon.com/AmazonS3/latest/userguide/GetStartedWithS3.html
- S3 bucket naming rules: https://docs.aws.amazon.com/AmazonS3/latest/userguide/bucketnamingrules.html
- S3 object key names: https://docs.aws.amazon.com/AmazonS3/latest/userguide/object-keys.html
- S3 regional endpoints: https://docs.aws.amazon.com/general/latest/gr/s3.html
- S3 virtual-hosted and path-style requests: https://docs.aws.amazon.com/AmazonS3/latest/userguide/VirtualHosting.html
- S3 Block Public Access: https://docs.aws.amazon.com/AmazonS3/latest/userguide/access-control-block-public-access.html
- S3 bucket policy examples: https://docs.aws.amazon.com/AmazonS3/latest/userguide/example-bucket-policies.html
- S3 CORS: https://docs.aws.amazon.com/AmazonS3/latest/userguide/cors.html
- CloudFront Origin Access Control for private S3 origins: https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/private-content-restricting-access-to-s3.html
- IAM least privilege: https://docs.aws.amazon.com/IAM/latest/UserGuide/best-practices.html
- IAM access keys: https://docs.aws.amazon.com/IAM/latest/UserGuide/id_credentials_access-keys.html

## Current application model

The application uses the D3 model from `D3-OVERVIEW.md`:

```text
Database stores: product.image_object_key
Backend returns: imageUrl = APP_MEDIA_PUBLIC_BASE_URL + "/" + image_object_key
Browser loads: imageUrl
```

Each product has **one image**. Admin create/patch requests include `imageKey` (S3 object key). Image files must already exist in the bucket.

Relevant files:

- `backend/src/main/java/backend/controller/AdminProductController.java`
- `backend/src/main/java/backend/service/product/ProductImageStorageService.java` (builds public URLs only)
- `backend/src/main/java/backend/config/MediaStorageProperties.java`
- `backend/src/main/resources/db/migration/V16__product_single_image.sql`
- `.env.example`

Admin endpoints:

```http
POST /api/admin/products
POST /api/admin/products/bulk
PATCH /api/admin/products/{productId}
```

Example create body:

```json
{
  "name": "Ball Bubble Candle",
  "description": "Hand-poured soy wax candle",
  "price": 12.99,
  "stockQuantity": 50,
  "brand": "CandleCo",
  "weightGrams": 200,
  "categoryId": 1,
  "imageKey": "candles/ball_bubble.jpg"
}
```

Do not send full public URLs as `imageKey`. Store only the object key (e.g. `candles/ball_bubble.jpg`).

## Storage client configuration

`MediaStorageProperties` reads public base URL and related settings from environment:

```properties
APP_MEDIA_REGION=...
APP_MEDIA_PATH_STYLE=...
APP_MEDIA_ENDPOINT=...
APP_MEDIA_BUCKET=...
APP_MEDIA_PUBLIC_BASE_URL=...
APP_MEDIA_ACCESS_KEY=...
APP_MEDIA_SECRET_KEY=...
```

Example in `eu-north-1` (see `.env.example`):

```properties
APP_MEDIA_REGION=eu-north-1
APP_MEDIA_PATH_STYLE=false
APP_MEDIA_ENDPOINT=https://s3.eu-north-1.amazonaws.com
APP_MEDIA_BUCKET=your-unique-product-media-bucket
APP_MEDIA_PUBLIC_BASE_URL=https://your-unique-product-media-bucket.s3.eu-north-1.amazonaws.com
```

AWS documents virtual-hosted-style URLs as the preferred long-term model (`APP_MEDIA_PATH_STYLE=false`).

Do not change this security/configuration behavior casually. If you want to modify the backend S3 configuration, propose the plan first because this changes the storage integration behavior.

## Recommended production architecture

Prefer this for production:

```text
Upload pipeline -> S3 bucket (private or public read on prefix)
Frontend image read -> CloudFront distribution -> S3 origin with Origin Access Control
```

Why:

- S3 bucket can stay private when using CloudFront OAC
- Browser traffic uses a stable CDN URL
- `APP_MEDIA_PUBLIC_BASE_URL` can point to CloudFront without changing stored object keys

Production public URL example:

```properties
APP_MEDIA_PUBLIC_BASE_URL=https://cdn.example.com
```

Returned product image URL:

```text
https://cdn.example.com/candles/ball_bubble.jpg
```

## Minimal no-CDN setup

Use this only for a simple deployment or early staging environment.

1. Create a general purpose S3 bucket.
2. Use a globally unique bucket name that follows AWS naming rules.
3. Set `APP_MEDIA_REGION` and `APP_MEDIA_PATH_STYLE` to match the bucket region and URL style.
4. Allow public read for product image objects under your prefix (e.g. `candles/*`).

Example public-read bucket policy:

```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Sid": "AllowPublicReadProductImages",
      "Effect": "Allow",
      "Principal": "*",
      "Action": "s3:GetObject",
      "Resource": "arn:aws:s3:::your-unique-product-media-bucket/candles/*"
    }
  ]
}
```

Important:

- S3 Block Public Access can override public bucket policies.
- Never grant public `s3:PutObject`, `s3:DeleteObject`, or `s3:ListBucket` to anonymous callers.

## Environment variables

Values from `.env.example` (AWS S3):

```properties
APP_MEDIA_REGION=eu-north-1
APP_MEDIA_PATH_STYLE=false
APP_MEDIA_ENDPOINT=https://s3.eu-north-1.amazonaws.com
APP_MEDIA_BUCKET=your-unique-product-media-bucket
APP_MEDIA_PUBLIC_BASE_URL=https://your-unique-product-media-bucket.s3.eu-north-1.amazonaws.com
APP_MEDIA_ACCESS_KEY=your-backend-access-key-id
APP_MEDIA_SECRET_KEY=your-backend-secret-access-key
APP_MEDIA_MAX_FILE_SIZE=5242880
```

AWS S3 plus CloudFront public reads:

```properties
APP_MEDIA_REGION=us-east-1
APP_MEDIA_PATH_STYLE=false
APP_MEDIA_ENDPOINT=https://s3.us-east-1.amazonaws.com
APP_MEDIA_BUCKET=your-unique-product-media-bucket
APP_MEDIA_PUBLIC_BASE_URL=https://cdn.example.com
APP_MEDIA_ACCESS_KEY=your-backend-access-key-id
APP_MEDIA_SECRET_KEY=your-backend-secret-access-key
APP_MEDIA_MAX_FILE_SIZE=5242880
```

Rules:

- Put these values in the deployment environment, not in committed source files.
- Keep `.env` and `backend/.env` local only.
- Do not expose AWS credentials to the frontend.

## CORS

For a plain `<img src="...">` load, S3 CORS is usually not required. Configure CORS if the frontend will fetch images with JavaScript or use canvas-based image pipelines.

## Admin product workflow

1. Authenticate as an admin user.
2. Upload image files to S3 (console, AWS CLI, or your import pipeline).
3. Create products with `POST /api/admin/products` or bulk with `POST /api/admin/products/bulk`, including `imageKey` for each product.
4. Verify reads:

```http
GET /api/products/42
GET /api/products
```

Expected result:

- Product detail and summary include `imageUrl`.
- The returned URL opens in the browser.
- The database row stores only `image_object_key`, not the full URL.

## Core product listing import sequence

For a curated initial catalog:

1. Prepare a product data file with name, description, price, stock quantity, brand, dimensions, category, and S3 object key.
2. Upload all images to S3 first.
3. Create categories if needed.
4. Create products via `POST /api/admin/products/bulk` (frontend CSV parser) or individual `POST /api/admin/products`.
5. Confirm `GET /api/products` shows `imageUrl` for every listed product.
6. Confirm every image URL resolves through S3 or CloudFront.

## Troubleshooting

Image URL does not open in browser:

- Check `APP_MEDIA_PUBLIC_BASE_URL`.
- Check bucket policy or CloudFront OAC.
- Check S3 Block Public Access if using the no-CDN public-read setup.
- Check the object exists at the key stored in `product.image_object_key`.

Product list has no image:

- Check `image_object_key` is set on the product row.
- Check `GET /api/products/{id}` returns `imageUrl`.
