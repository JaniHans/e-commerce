# I Love Shopping

`i-love-shopping` is a backend-first B2C e-commerce project. It is being built in stages, starting with the core system: authentication, database design, product catalog structure, carts, orders, payments, and the supporting domain model needed for a larger storefront later.

## Prerequisites

- Java 21
- Docker Desktop or Docker Engine with Docker Compose
- PowerShell on Windows or a compatible shell
- A PostgreSQL instance if you do not want to run the database through Docker
- Google OAuth credentials

The project includes the Maven Wrapper, so a separate Maven installation is not required.

## Tech Stack

- Java 21
- Spring Boot 4
- Spring Security
- OAuth2 Client / Resource Server support
- Spring Data JPA
- Flyway
- PostgreSQL
- Docker Compose
- Lombok

## Local Setup

Recommended development flow: run PostgreSQL in Docker and run the backend locally.

### 1. Create local environment configuration

```powershell
cp .env.example .env
cp .env.example backend/.env
```

There are two local env files because the application can run in two different ways:

- `.env` at the repository root is read by Docker Compose.
- `backend/.env` is read when you run the backend from `backend` with Maven.
- Keep the same secret values in both files. The datasource host is the normal exception: Docker Compose wires the backend to the `postgres` service, while local Maven uses `localhost`.

Minimum values to set for local development:

```properties
POSTGRES_DB=i-love-shopping
POSTGRES_USER=postgres
POSTGRES_PASSWORD=postgres
SPRING_DATASOURCE_URL=your-local-postgres-jdbc-url

GOOGLE_CLIENT_ID=your-google-client-id
GOOGLE_CLIENT_SECRET=your-google-client-secret

JWT_ACCESS_SECRET=base64-encoded-32-plus-byte-secret
JWT_REFRESH_SECRET=base64-encoded-32-plus-byte-secret

TWO_FACTOR_ENCRYPTION_KEY=base64-encoded-32-byte-secret
TWO_FACTOR_ISSUER=NaturalMente Amati
```

Generate the JWT and TOTP encryption secrets with either OpenSSL:

```powershell
openssl rand -base64 32
```

Or PowerShell:

```powershell
[Convert]::ToBase64String([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
```

`TWO_FACTOR_ENCRYPTION_KEY` is required even in local development. It encrypts stored TOTP shared secrets in the database. Do not commit the real value. If you change it after enrolling a user in 2FA, existing stored TOTP secrets cannot be decrypted; reset the local database or disable/re-enroll 2FA for that user.

For TOTP local development, the defaults in `.env.example` are usually enough:

```properties
TWO_FACTOR_CHALLENGE_TTL=60s
TWO_FACTOR_MAX_FAILURES=5
TWO_FACTOR_RECOVERY_CODE_COUNT=10
TWO_FACTOR_TIME_STEP_SECONDS=30
TWO_FACTOR_CODE_DIGITS=6
TWO_FACTOR_VERIFICATION_WINDOW=1
TWO_FACTOR_VERIFY_RATE_LIMIT_MAX_ATTEMPTS=10
TWO_FACTOR_VERIFY_RATE_LIMIT_WINDOW=1m
```

Only change those values when you are deliberately testing expiry, clock drift, or rate-limiting behavior.

SMTP is not required for normal local development. With the default `dev` profile, password reset emails are not sent through SMTP; the backend logs the reset link instead. Use the SMTP values only when you explicitly want to test real email delivery with the `prod` profile:

```properties
SPRING_PROFILES_ACTIVE=prod
SPRING_MAIL_HOST=smtp.gmail.com
SPRING_MAIL_PORT=587
SPRING_MAIL_USERNAME=your-email@gmail.com
SPRING_MAIL_PASSWORD=your-16-character-google-app-password
PASSWORD_RESET_EMAIL_FROM=your-email@gmail.com
PASSWORD_RESET_FRONTEND_URL=your-frontend-reset-password-url
OAUTH_SUCCESS_REDIRECT_URL=your-oauth-success-redirect-url
OAUTH_FAILURE_REDIRECT_URL=your-oauth-failure-redirect-url
OAUTH_TWO_FACTOR_REDIRECT_URL=your-oauth-two-factor-redirect-url
```

For Gmail SMTP, use a Google App Password created under 2-Step Verification. Do not use your normal Google account password. When `SPRING_PROFILES_ACTIVE=prod` is set, the dev localhost fallbacks no longer apply, so the `OAUTH_*_REDIRECT_URL` and `PASSWORD_RESET_FRONTEND_URL` values must be present. References: [Spring Boot email support](https://docs.spring.io/spring-boot/reference/io/email.html), [Gmail SMTP settings](https://support.google.com/mail/answer/7126229), and [Google App Passwords](https://support.google.com/accounts/answer/185833).

### 2. Start PostgreSQL and Backend

Running backend in local development: start only PostgreSQL in Docker, then run the backend from `backend` so it reads `backend/.env`.

```powershell
docker compose up -d postgres
cd backend
.\mvnw.cmd spring-boot:run
cd ..
```

Full Docker flow: run PostgreSQL and the backend in Docker. This uses the root `.env`.

```powershell
docker compose up --build
```
The backend uses the port configured by `server.port` in `backend/src/main/resources/application.properties`.

### 3. Product catalog dev data (optional)

For browsing products with images locally, configure AWS S3 media env vars from `.env.example` in both `.env` files, upload images to the bucket, then create products through the admin API:

```powershell
docker compose up -d postgres
cd backend
.\mvnw.cmd spring-boot:run
```

Use admin endpoints to create catalog data (single create, bulk, or patch). Each product requires an `imageKey` pointing at a file already present in S3.

Reset local catalog data:

```powershell
docker compose down -v
docker compose up -d postgres
```

Public catalog endpoints (GET only):

- `GET /api/products`
- `GET /api/products/{id}`
- `GET /api/categories`

Admin write endpoints require `ADMIN` authority under `/api/admin/products/**`.

Product catalog architecture: see [docs/architecture/PRODUCT.md](docs/architecture/PRODUCT.md).

## How To Run Tests

PowerShell:

```powershell
cd backend
.\mvnw.cmd test
cd ..
```

## API Documentation



## Deployment

TBD.

