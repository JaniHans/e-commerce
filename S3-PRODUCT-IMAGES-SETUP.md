# S3 Product Images Setup

This guide explains how product images are served and what the backend needs to configure.

Official references:

- S3 object key names: https://docs.aws.amazon.com/AmazonS3/latest/userguide/object-keys.html
- S3 virtual-hosted requests: https://docs.aws.amazon.com/AmazonS3/latest/userguide/VirtualHosting.html
- S3 Block Public Access: https://docs.aws.amazon.com/AmazonS3/latest/userguide/access-control-block-public-access.html
- S3 bucket policy examples: https://docs.aws.amazon.com/AmazonS3/latest/userguide/example-bucket-policies.html
- CloudFront Origin Access Control: https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/private-content-restricting-access-to-s3.html

## Current application model

```text
Database stores: product.image_object_key
Backend returns: imageUrl = APP_MEDIA_PUBLIC_BASE_URL + "/" + image_object_key
Browser loads: imageUrl directly from S3 or CloudFront
```

Each product has **one image**. Admin create/patch requests include `imageKey` (S3 object key). Image files must already exist in the bucket before the product row is created.

The backend does **not** upload to S3. It only builds public URLs at read time.

Relevant files:

- `backend/src/main/java/backend/service/product/ProductImageStorageService.java`
- `backend/src/main/java/backend/config/MediaStorageProperties.java`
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

## Backend environment variable

Only one env var is required for the backend:

```properties
APP_MEDIA_PUBLIC_BASE_URL=https://your-unique-product-media-bucket.s3.eu-north-1.amazonaws.com
```

In production you can point this at CloudFront instead:

```properties
APP_MEDIA_PUBLIC_BASE_URL=https://cdn.example.com
```

Returned product image URL:

```text
https://cdn.example.com/candles/ball_bubble.jpg
```

S3 credentials, bucket name, region, and upload limits are **not** backend concerns in this model. Upload images via AWS Console, CLI, or your own import pipeline, then reference the object key in the admin API.

## S3 bucket setup (outside the backend)

1. Create a bucket and upload product images under a prefix (e.g. `candles/`).
2. Allow public read on that prefix, or front the bucket with CloudFront OAC.
3. Set `APP_MEDIA_PUBLIC_BASE_URL` to match how browsers reach those objects.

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

## Admin workflow

1. Authenticate as admin.
2. Upload image files to S3.
3. Create products with `POST /api/admin/products` or bulk with `POST /api/admin/products/bulk`, including `imageKey`.
4. Verify `GET /api/products` returns `imageUrl` for each product.

## Troubleshooting

Image URL does not open in browser:

- Check `APP_MEDIA_PUBLIC_BASE_URL`.
- Check bucket policy or CloudFront OAC.
- Check the object exists at the key stored in `product.image_object_key`.

Product list has no image:

- Check `image_object_key` is set on the product row.
