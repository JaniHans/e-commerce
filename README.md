# I Love Shopping

`i-love-shopping` is a backend-first B2C e-commerce project. It is being built in stages, starting with the core system: authentication, database design, product catalog structure, carts, orders, payments, and the supporting domain model needed for a larger storefront later.

## Prerequisites

Docker-only review (Project 2 extras):

- [Docker Desktop](https://docs.docker.com/desktop/) or Docker Engine with Compose
- [Stripe CLI](https://docs.stripe.com/stripe-cli) for webhook forwarding (`stripe listen`)

Optional host development (not required to run the stack):

- Java 21 (Maven Wrapper is included)
- Node.js 22 for `npm run dev`
- PowerShell on Windows or a POSIX shell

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

## Docker-first quick start

Host tools needed: Docker and Stripe CLI. Copy the env template, fill the three encryption secrets, then start everything:

```powershell
cp .env.example .env
# set JWT_ACCESS_SECRET, TWO_FACTOR_ENCRYPTION_KEY, ORDER_DATA_ENCRYPTION_KEY
.\start.ps1
# or: docker compose up --build
```

```sh
cp .env.example .env
# set JWT_ACCESS_SECRET, TWO_FACTOR_ENCRYPTION_KEY, ORDER_DATA_ENCRYPTION_KEY
./start.sh
```

If `.env` is missing, `start.ps1` / `start.sh` copies `.env.example` and exits so you can fill secrets.

- Storefront: http://localhost:5173
- API: http://localhost:8080
- Mailpit (outbound email UI in Compose): http://localhost:8025
- RabbitMQ management: http://localhost:15672

In a second terminal, forward Stripe webhooks:

```powershell
stripe listen --forward-to localhost:8080/api/payments/webhooks/stripe
```

Put the printed `whsec_...` into `STRIPE_WEBHOOK_SECRET` and restart the backend container if the secret changed.

Compose runs PostgreSQL, RabbitMQ, Mailpit, the Spring Boot API, and an nginx-built frontend. Java and Node are not required on the host. Gmail SMTP is not required in Docker; Mailpit captures mail.

## Local Setup (optional host-dev)

### 1. Create environment files from the template

```powershell
cp .env.example .env
cp .env.example backend/.env
cp frontend/.env.local.example frontend/.env.local
```

| File | Used by | Datasource host |
|------|---------|-----------------|
| `.env` (repo root) | Docker Compose (`env_file`) | Overridden to the `postgres` Compose service (`postgres:5432`) |
| `backend/.env` | Local `mvn spring-boot:run` | `localhost` (keep the template value) |
| `frontend/.env.local` | Vite frontend | n/a |

Keep the same secret values in root `.env` and `backend/.env`. Compose JDBC host is the `postgres` service name, not `POSTGRES_USER`.

Configure these secrets (everything else can stay as in `.env.example`):

**Google OAuth** — create an OAuth 2.0 Web client in [Google Cloud Credentials](https://console.cloud.google.com/apis/credentials):

- `GOOGLE_CLIENT_ID`
- `GOOGLE_CLIENT_SECRET`

**reCAPTCHA v3** — create a site in [reCAPTCHA Admin](https://www.google.com/recaptcha/admin):

- `CAPTCHA_SECRET` (server secret, in root / backend `.env`)
- `VITE_RECAPTCHA_SITE_KEY` (frontend site key, in `frontend/.env.local`)

**JWT and encryption keys** — generate independent base64 secrets (32 bytes each):

- `JWT_ACCESS_SECRET`
- `TWO_FACTOR_ENCRYPTION_KEY`
- `ORDER_DATA_ENCRYPTION_KEY` — AES-256-GCM at rest for order contact details, shipping address snapshots, and Stripe PaymentIntent ids (`provider_reference`). Must not reuse the 2FA key. Losing this key makes existing encrypted rows unreadable. Rows written before encryption (no `v1:` prefix) are still readable as plaintext until the next update, which rewrites them as `v1:` ciphertext.

```powershell
openssl rand -base64 32
```

```powershell
[Convert]::ToBase64String([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
```

**Gmail SMTP** (only when testing real email delivery) — use a [Google App Password](https://myaccount.google.com/apppasswords), not your account password. SMTP settings: [Gmail SMTP](https://support.google.com/mail/answer/7126229).

- `SPRING_MAIL_USERNAME`
- `SPRING_MAIL_PASSWORD`

Also set `APP_MEDIA_PUBLIC_BASE_URL` to your S3 (or CDN) public base URL.

**Guest cart** (required — copy from `.env.example`):

- `CART_GUEST_COOKIE_NAME` — HttpOnly cookie that identifies an anonymous cart
- `CART_GUEST_TTL_DAYS` — cookie and guest cart `expires_at` lifetime in days
- `CART_GUEST_COOKIE_SECURE` — `false` for local HTTP; `true` when the API is served over HTTPS
- `APP_CORS_ALLOWED_ORIGINS` — comma-separated frontend origins allowed to send the cart cookie

Logged-in shoppers use a persistent cart keyed by `user_id`. Guests rely on the cookie (or `X-Cart-Guest` header for non-browser clients). When a user logs in with a guest cookie still present, guest lines merge into the user cart (same `product_id` quantities are summed, capped to stock) and the guest cookie is cleared. Frontend does not need extra `VITE_*` keys for the cart cookie.

**Checkout shipping** (required — copy from `.env.example`):

- `CHECKOUT_ALLOWED_COUNTRIES` — comma-separated ISO 3166-1 alpha-2 codes (example: `EE,FI,LV,LT,DE`)
- `CHECKOUT_SHIPPING_STANDARD_AMOUNT` / `CHECKOUT_SHIPPING_EXPRESS_AMOUNT` — shipping prices in EUR added to the merchandise subtotal
- `CHECKOUT_PENDING_TTL` — how long a pending order may hold stock (default `30m`); a scheduled worker cancels the Stripe PaymentIntent and restores stock
- `CHECKOUT_EXPIRY_INTERVAL` — how often that worker runs (default `5m`)
- `CHECKOUT_GUEST_ORDER_COOKIE_NAME` — HttpOnly cookie that authorizes guest payment confirm (random token, not the order id)
- `CHECKOUT_GUEST_ORDER_TTL_DAYS` — guest confirm cookie lifetime in days
- `CHECKOUT_GUEST_ORDER_COOKIE_SECURE` — `false` for local HTTP; `true` when the API is served over HTTPS

**Google Address Validation** — enable the [Address Validation API](https://developers.google.com/maps/documentation/address-validation/cloud-setup) in Google Cloud, create an API key, restrict it to that API, and enable billing:

- `ADDRESS_VALIDATION_ENABLED` — `false` for local/CI (syntactic checks only); `true` to call Google before writing an order
- `GOOGLE_ADDRESS_VALIDATION_API_KEY` — Maps API key (separate from the OAuth client secret). Unused when validation is disabled
- `ADDRESS_VALIDATION_BASE_URL` — defaults to Google `v1:validateAddress`; override in tests
- Frontend does not need a `VITE_*` key; the API key stays on the backend

If Google is unreachable while validation is enabled, checkout returns HTTP 503 and does not create an order.

**Order history** (signed-in shoppers, JWT):

- `GET /api/orders` lists only that user's orders (`user_id`). Optional query: `status` (`pending|paid|shipped|delivered|cancelled`), `sort` (`date_desc` default, `date_asc`, `status_asc`, `status_desc`), `page`, `size` (clamped to 50).
- `GET /api/orders/{orderId}` returns lines, totals, shipping snapshot, payment status, and a derived status timeline. Wrong owner or a guest order is `404`.
- `POST /api/orders/{orderId}/cancel` works only while the order is `pending`. Settlement restores stock (same path as pending-hold expiry); the user cart is restored afterwards. There is no Stripe refund. Other statuses return `409` with `code=ORDER_NOT_CANCELLABLE`.
- Storefront: `/account/orders` (NavBar **Orders**). Guests stay on the checkout confirmation cookie; they cannot list or cancel through this API.

Contact, shipping address, and `payment.provider_reference` are encrypted at rest with AES-256-GCM (`ORDER_DATA_ENCRYPTION_KEY`, same `openssl rand -base64 32` as JWT/2FA). The API returns decrypted shipping addresses; PaymentIntent ids never go to the client. PAN/CVV never reach this application. Guest account email/name in `guest_user` is not part of this encryption set.

**Stripe test payments** — create sandbox keys in the [Stripe Dashboard](https://dashboard.stripe.com/test/apikeys):

- `STRIPE_SECRET_KEY` — secret key (`sk_test_...`), backend only, never a `VITE_*` variable
- `STRIPE_CURRENCY` — ISO 4217 lowercase code charged on PaymentIntents (example: `eur`)
- `STRIPE_WEBHOOK_SECRET` — webhook signing secret (`whsec_...`) from the Dashboard or Stripe CLI. Backend only
- `STRIPE_CONNECT_TIMEOUT` / `STRIPE_READ_TIMEOUT` — Stripe HTTP timeouts (example: `5s` / `15s`)
- `VITE_STRIPE_PUBLISHABLE_KEY` — publishable key (`pk_test_...`) for Stripe.js / Payment Element in `frontend/.env.local` and Compose

Card number, expiry, and CVC are entered in [Stripe Payment Element](https://docs.stripe.com/payments/payment-element). They never reach this application's servers or database (PCI DSS: do not store PAN/CVV). Checkout holds stock when the order is created. Stripe webhooks are the source of truth for payment status and are **required** to release stock after a failed or cancelled payment.

Forward webhooks with [Stripe CLI](https://docs.stripe.com/stripe-cli):

```powershell
stripe listen --forward-to localhost:8080/api/payments/webhooks/stripe
```

Use the printed `whsec_...` value as `STRIPE_WEBHOOK_SECRET`.

[Test cards](https://docs.stripe.com/testing):

- Success: `4242 4242 4242 4242` (any future expiry, any 3-digit CVC)
- Insufficient funds: `4000 0000 0000 9995`
- Expired card: use an expiry in the past, or the expired-card decline card from the Stripe testing table
- Invalid number: `4242 4242 4242 4241` (fails Stripe.js validation) or `invalid_number` decline cards from the same table

Gateway timeout is returned as HTTP 503 with ProblemDetail `code=GATEWAY_TIMEOUT` when Stripe cannot be reached.

**RabbitMQ** (payment status queue):

- `SPRING_RABBITMQ_HOST` / `SPRING_RABBITMQ_PORT` / `SPRING_RABBITMQ_USERNAME` / `SPRING_RABBITMQ_PASSWORD`
- `APP_PAYMENTS_QUEUE_ENABLED` — `true` in Docker/prod; unit tests set `false`
- `APP_RABBITMQ_EXCHANGE` (`payments`), `APP_RABBITMQ_QUEUE` (`payment.status`), `APP_RABBITMQ_DLQ` (`payment.status.dlq`), `APP_RABBITMQ_ROUTING_KEY`

Management UI (Compose): `http://localhost:15672`. Local backend without Compose: `docker compose up -d postgres rabbitmq`.

**Logging**:

- `LOGGING_LEVEL_ROOT` — default `INFO`
- `LOGGING_FILE_NAME` — rolling file, default `LOGS/application.log`
- Requests log method, path, status, and duration only. Correlation id uses header `X-Correlation-Id` (also returned on the response). Do not log PAN, CVC, client secrets, or full email addresses.

**Order confirmation email** (sent after payment succeeds) and **payment-failed email**:

- `ORDER_CONFIRMATION_EMAIL_FROM`
- `ORDER_CONFIRMATION_EMAIL_SUBJECT`
- `ORDER_PAYMENT_FAILED_EMAIL_SUBJECT`
- `ORDER_REFUND_EMAIL_SUBJECT`

Local/non-prod profiles log the email instead of SMTP. Docker Compose routes SMTP to Mailpit (`http://localhost:8025`). Host-dev production profile can use Gmail SMTP as for password recovery.

### 2. Start PostgreSQL and Backend

**Full Docker flow (recommended for review):** PostgreSQL, RabbitMQ, Mailpit, backend, and frontend. Compose injects root `.env` into the backend; `VITE_*` keys are build args for the frontend image.

```powershell
docker compose up --build
```

**Local development:** PostgreSQL and RabbitMQ in Docker, backend on the host (reads `backend/.env`).

```powershell
docker compose up -d postgres rabbitmq
cd backend
.\mvnw.cmd spring-boot:run
# or: ./mvnw spring-boot:run
cd ..
```

**Frontend on the host instead** (when only postgres/backend run in Docker):

```powershell
cd frontend
npm install
npm run dev
```

## How To Run Tests

PowerShell:

```powershell
cd backend
.\mvnw.cmd test
# or: ./mvnw test
cd ..
```

## API Documentation

OpenAPI specification: [docs/api/openapi.yaml](docs/api/openapi.yaml).

## Deployment

Run the same Compose stack used for review. Host prerequisites remain Docker and Stripe CLI.

```powershell
cp .env.example .env
# fill secrets, Stripe keys, OAuth, and APP_CORS_ALLOWED_ORIGINS for the public frontend origin
docker compose up --build -d
```

Set `CART_GUEST_COOKIE_SECURE=true` and HTTPS frontend origins in `APP_CORS_ALLOWED_ORIGINS` when the site is served over TLS. Do not put Stripe secret keys (`sk_`, `whsec_`) in `VITE_*` variables.
