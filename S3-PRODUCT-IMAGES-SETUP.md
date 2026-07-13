# S3 Product Images Setup

This guide explains how to configure Amazon S3 for product listing images and how that setup connects to the current admin product image upload flow.

Official references:

- Amazon S3 getting started: https://docs.aws.amazon.com/AmazonS3/latest/userguide/GetStartedWithS3.html
- S3 bucket naming rules: https://docs.aws.amazon.com/AmazonS3/latest/userguide/bucketnamingrules.html
- S3 object key names: https://docs.aws.amazon.com/AmazonS3/latest/userguide/object-keys.html
- S3 regional endpoints: https://docs.aws.amazon.com/general/latest/gr/s3.html
- S3 virtual-hosted and path-style requests: https://docs.aws.amazon.com/AmazonS3/latest/userguide/VirtualHosting.html
- S3 Block Public Access: https://docs.aws.amazon.com/AmazonS3/latest/userguide/access-control-block-public-access.html
- S3 bucket policy examples: https://docs.aws.amazon.com/AmazonS3/latest/userguide/example-bucket-policies.html
- S3 CORS: https://docs.aws.amazon.com/AmazonS3/latest/userguide/cors.html
- AWS SDK for Java 2.x S3 examples: https://docs.aws.amazon.com/sdk-for-java/latest/developer-guide/java_s3_code_examples.html
- AWS SDK for Java 2.x S3 endpoint/path-style configuration: https://docs.aws.amazon.com/sdk-for-java/latest/developer-guide/examples-s3.html
- IAM least privilege: https://docs.aws.amazon.com/IAM/latest/UserGuide/best-practices.html
- IAM access keys: https://docs.aws.amazon.com/IAM/latest/UserGuide/id_credentials_access-keys.html
- CloudFront Origin Access Control for private S3 origins: https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/private-content-restricting-access-to-s3.html
- Spring multipart forms: https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-methods/multipart-forms.html
- Spring `MultipartFile`: https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/web/multipart/MultipartFile.html
- OWASP File Upload Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/File_Upload_Cheat_Sheet.html

## Current application model

The application already uses the D3 model from `D3-OVERVIEW.md`:

```text
Database stores: product_image.object_key
Backend returns: imageUrl = APP_MEDIA_PUBLIC_BASE_URL + "/" + object_key
Browser loads: imageUrl
```

The admin image upload flow is backend-proxied:

```text
Admin -> Backend multipart upload -> S3 PutObject -> PostgreSQL product_image row
```

Relevant files:

- `backend/src/main/java/backend/controller/AdminProductController.java`
- `backend/src/main/java/backend/service/product/ProductImageStorageService.java`
- `backend/src/main/java/backend/config/MediaStorageConfig.java`
- `backend/src/main/java/backend/config/MediaStorageProperties.java`
- `backend/src/main/resources/db/migration/V14__migration_product_catalog.sql`
- `.env.example`

Current upload endpoint:

```http
POST /api/admin/products/{productId}/images
Content-Type: multipart/form-data
Authorization: Bearer <admin-access-token>
```

Form fields:

- `file`: required file part.
- `altText`: optional text.
- `primary`: optional boolean, defaults to `false`.

Current accepted file types:

- `image/jpeg`
- `image/png`
- `image/webp`

Current default max file size:

- `APP_MEDIA_MAX_FILE_SIZE=5242880`
- 5 MiB.

The backend generates object keys like:

```text
products/{productId}/{uuid}.webp
products/{productId}/{uuid}.jpg
products/{productId}/{uuid}.png
```

Do not manually insert public image URLs into `product_image.object_key`. Store only the object key.

## Compatibility note for the current code

`MediaStorageConfig` currently hardcodes:

```java
Region.US_EAST_1
forcePathStyle(true)
endpointOverride(...)
```

That is ideal for local MinIO. For AWS S3 without changing code, use a normal S3 bucket in `us-east-1` and a path-style endpoint:

```properties
APP_MEDIA_ENDPOINT=https://s3.us-east-1.amazonaws.com
APP_MEDIA_BUCKET=your-unique-product-media-bucket
APP_MEDIA_PUBLIC_BASE_URL=https://s3.us-east-1.amazonaws.com/your-unique-product-media-bucket
```

For a production-grade AWS setup in another region, parameterize the region and path-style flag in `MediaStorageConfig` before deployment. AWS supports path-style today, but AWS documents virtual-hosted-style URLs as the preferred long-term model.

Recommended future production config shape:

```properties
APP_MEDIA_REGION=eu-west-1
APP_MEDIA_PATH_STYLE=false
APP_MEDIA_ENDPOINT=https://s3.eu-west-1.amazonaws.com
APP_MEDIA_PUBLIC_BASE_URL=https://cdn.example.com
```

Do not change this security/configuration behavior casually. If you want to modify the backend S3 configuration, propose the plan first because this changes the storage integration behavior.

## Recommended production architecture

Prefer this for production:

```text
Backend admin upload -> private S3 bucket
Frontend image read -> CloudFront distribution -> S3 origin with Origin Access Control
```

Why:

- The backend is the only writer.
- S3 bucket can stay private.
- Browser traffic uses a stable CDN URL.
- `APP_MEDIA_PUBLIC_BASE_URL` can point to CloudFront without changing stored object keys.

Production public URL example:

```properties
APP_MEDIA_PUBLIC_BASE_URL=https://cdn.example.com
```

Returned product image URL:

```text
https://cdn.example.com/products/42/5e9e1b0d-9c4d-40d4-a28a-0d09ec2db56d.webp
```

## Minimal no-CDN setup

Use this only for a simple deployment or early staging environment.

1. Create a general purpose S3 bucket.
2. Use a globally unique bucket name that follows AWS naming rules.
3. Use `us-east-1` unless the application code is updated to read the region from configuration.
4. Keep write permissions private.
5. Allow public read only for product image objects under `products/*`.

Example public-read bucket policy for product images only:

```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Sid": "AllowPublicReadProductImages",
      "Effect": "Allow",
      "Principal": "*",
      "Action": "s3:GetObject",
      "Resource": "arn:aws:s3:::your-unique-product-media-bucket/products/*"
    }
  ]
}
```

Important:

- S3 Block Public Access can override public bucket policies.
- If you use this no-CDN public-read setup, you must intentionally allow the bucket policy that exposes `products/*`.
- Never grant public `s3:PutObject`, `s3:DeleteObject`, `s3:ListBucket`, or access to non-product prefixes.

## IAM permissions for the backend

Create an IAM principal for the backend runtime. In production, prefer an IAM role attached to the compute runtime. Use long-lived access keys only when the hosting environment cannot use roles.

Minimal backend policy:

```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Sid": "WriteAndDeleteProductImages",
      "Effect": "Allow",
      "Action": [
        "s3:PutObject",
        "s3:DeleteObject"
      ],
      "Resource": "arn:aws:s3:::your-unique-product-media-bucket/products/*"
    }
  ]
}
```

Optional additions:

- Add `s3:GetObject` on `arn:aws:s3:::your-unique-product-media-bucket/products/*` only if backend read-back or metadata verification is added later.
- Add `s3:ListBucket` only if code needs listing. The current admin upload path does not require listing.
- Add `s3:HeadBucket` only if production startup code checks bucket existence. Disable dev seeding in production instead of granting bucket creation.

Do not give the backend full `AmazonS3FullAccess` for this application.

## Environment variables

Local MinIO values from `.env.example`:

```properties
MINIO_ROOT_USER=minioadmin
MINIO_ROOT_PASSWORD=minioadmin
APP_MEDIA_ENDPOINT=http://localhost:9000
APP_MEDIA_BUCKET=i-love-shopping-media
APP_MEDIA_PUBLIC_BASE_URL=http://localhost:9000/i-love-shopping-media
APP_MEDIA_ACCESS_KEY=minioadmin
APP_MEDIA_SECRET_KEY=minioadmin
APP_MEDIA_MAX_FILE_SIZE=5242880
APP_SEED_ENABLED=true
```

AWS S3 no-code setup in `us-east-1`:

```properties
APP_MEDIA_ENDPOINT=https://s3.us-east-1.amazonaws.com
APP_MEDIA_BUCKET=your-unique-product-media-bucket
APP_MEDIA_PUBLIC_BASE_URL=https://s3.us-east-1.amazonaws.com/your-unique-product-media-bucket
APP_MEDIA_ACCESS_KEY=your-backend-access-key-id
APP_MEDIA_SECRET_KEY=your-backend-secret-access-key
APP_MEDIA_MAX_FILE_SIZE=5242880
APP_SEED_ENABLED=false
```

AWS S3 plus CloudFront public reads:

```properties
APP_MEDIA_ENDPOINT=https://s3.us-east-1.amazonaws.com
APP_MEDIA_BUCKET=your-unique-product-media-bucket
APP_MEDIA_PUBLIC_BASE_URL=https://cdn.example.com
APP_MEDIA_ACCESS_KEY=your-backend-access-key-id
APP_MEDIA_SECRET_KEY=your-backend-secret-access-key
APP_MEDIA_MAX_FILE_SIZE=5242880
APP_SEED_ENABLED=false
```

Rules:

- Put these values in the deployment environment, not in committed source files.
- Keep `.env` and `backend/.env` local only.
- Do not expose AWS credentials to the frontend.
- Set `APP_SEED_ENABLED=false` outside local development.

## CORS

For a plain `<img src="...">` load, S3 CORS is usually not required. Configure CORS if the frontend will fetch images with JavaScript, draw them to canvas, read response headers, or use a custom browser image pipeline that requires cross-origin access.

Minimal GET/HEAD CORS example:

```json
[
  {
    "AllowedOrigins": [
      "https://your-frontend-domain.example"
    ],
    "AllowedMethods": [
      "GET",
      "HEAD"
    ],
    "AllowedHeaders": [
      "*"
    ],
    "ExposeHeaders": [
      "ETag"
    ],
    "MaxAgeSeconds": 3000
  }
]
```

Do not configure browser upload CORS for admin product images unless the architecture changes to direct browser-to-S3 uploads. The current D5 flow uploads through the backend.

## Admin product upload workflow

1. Authenticate as an admin user.
2. Create the product through:

```http
POST /api/admin/products
```

3. Read the returned `id`.
4. Upload one product image:

```powershell
curl.exe -X POST "http://localhost:8080/api/admin/products/42/images?primary=true" `
  -H "Authorization: Bearer <admin-access-token>" `
  -F "file=@C:\path\to\image.webp;type=image/webp" `
  -F "altText=Soy wax candle in glass jar"
```

5. Upload additional images by repeating the same endpoint with `primary=false`.
6. Verify product reads:

```http
GET /api/products/42
GET /api/products
```

Expected result:

- Product detail has `images[].imageUrl`.
- Product summary has `primaryImageUrl`.
- The returned URL opens in the browser.
- The database row stores only `object_key`, not the full URL.

## Core product listing import sequence

For a curated initial catalog:

1. Prepare a product data file with name, description, price, stock quantity, brand, dimensions, category, and local image path.
2. Create categories first.
3. Create each product with `POST /api/admin/products`.
4. Keep a local mapping of source SKU/name to returned product `id`.
5. Upload the primary image for each product with `primary=true`.
6. Upload gallery images for the same product with `primary=false`.
7. Confirm `GET /api/products` shows a `primaryImageUrl` for every listed product.
8. Confirm every image URL resolves through S3 or CloudFront.

Do not bulk-load image URLs directly into PostgreSQL. Let the backend upload file bytes to S3 and create `product_image` rows so object keys, content type, file size, primary flag, and sort order stay consistent with the application.

## Validation and security checklist

Already implemented in the current backend:

- Admin endpoint is under `/api/admin/products/**`.
- Only `image/jpeg`, `image/png`, and `image/webp` are allowed.
- Magic bytes are checked.
- SVG is not allowed.
- Client filenames are not trusted for object keys.
- The server generates object keys.
- Max file size is enforced by `APP_MEDIA_MAX_FILE_SIZE`.

Production additions to consider before real customer traffic:

- Configure Spring multipart max file/request size to match `APP_MEDIA_MAX_FILE_SIZE`.
- Add malware scanning before making uploaded objects public.
- Normalize images to a predictable format and size if product images come from untrusted admin machines.
- Store width and height in `product_image.width_px` and `product_image.height_px`.
- Use CloudFront OAC instead of public S3 reads.
- Enable S3 server-side encryption.
- Enable S3/CloudFront access logging or CloudTrail data events if audit requirements justify the cost.
- Add lifecycle rules for deleted or abandoned objects if soft-delete behavior leaves stale files.

## Troubleshooting

`403 AccessDenied` on upload:

- Check backend IAM policy has `s3:PutObject` for `arn:aws:s3:::bucket/products/*`.
- Check credentials are the backend credentials, not frontend values.
- Check bucket name matches `APP_MEDIA_BUCKET`.

`SignatureDoesNotMatch` or region redirect errors:

- With current code, use `us-east-1`.
- If using another region, update `MediaStorageConfig` to configure the real region.

Image uploads but browser cannot open `imageUrl`:

- Check `APP_MEDIA_PUBLIC_BASE_URL`.
- Check bucket policy or CloudFront OAC.
- Check S3 Block Public Access if using the no-CDN public-read setup.
- Check object key exists under `products/{productId}/...`.

`415` or validation error on upload:

- Send `multipart/form-data`.
- Use the form part name `file`.
- Use one of the accepted content types.
- Make sure file bytes match the declared content type.

Product list has no image:

- Check the uploaded image row is not soft-deleted.
- Check one image has `is_primary=true`, or at least one non-deleted image exists.
- Check `GET /api/products/{id}` returns `images[]`.

