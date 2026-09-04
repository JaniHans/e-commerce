# I Love Shopping

Full-stack B2C web shop built with Spring Boot, React, PostgreSQL, RabbitMQ, Stripe, and Docker
Compose. It includes authentication, product discovery, guest and signed-in carts, checkout,
payments, order management, reviews, an admin console, and security controls.

## Prerequisites

- [Docker Desktop](https://docs.docker.com/desktop/) or Docker Engine with Compose
- [Stripe CLI](https://docs.stripe.com/stripe-cli) for local payment webhooks

Java 21 and Node.js 22 are optional and needed only when running the backend or frontend directly on
the host.

## Local setup

### 1. Create local environment files

PowerShell:

```powershell
Copy-Item .env.example .env
Copy-Item .env.example backend/.env
Copy-Item frontend/.env.local.example frontend/.env.local
```

Set the required local values by following the comments in
[`.env.example`](.env.example) and
[`frontend/.env.local.example`](frontend/.env.local.example). Do not commit `.env` files.

### 2. Generate the localhost TLS certificate

```powershell
New-Item -ItemType Directory -Force certs | Out-Null
docker run --rm -v "${PWD}/certs:/certs" alpine:3.20 sh -c "apk add --no-cache openssl && openssl req -x509 -nodes -days 365 -newkey rsa:2048 -keyout /certs/localhost.key -out /certs/localhost.crt -subj '/CN=localhost' -addext 'subjectAltName=DNS:localhost'"
```

### 3. Build and run the complete stack

```powershell
docker compose up --build
```

Open:

- Storefront: `https://localhost`
- Backend health: `http://localhost:8080/actuator/health`
- Mailpit: `http://localhost:8025`
- RabbitMQ management: `http://localhost:15672`

The localhost certificate is self-signed, so the browser may require manual confirmation.

### 4. Forward Stripe webhooks

Run in another terminal:

```powershell
stripe listen --forward-to localhost:8080/api/payments/webhooks/stripe
```

Put the printed webhook secret in `.env` as instructed there, then restart the backend:

```powershell
docker compose restart backend
```

### 5. Stop the stack

```powershell
docker compose down
```

Add `--volumes` only when the local database may be deleted.

## Optional host development

Backend with PostgreSQL and RabbitMQ in Docker:

```powershell
docker compose up -d postgres rabbitmq
Set-Location backend
.\mvnw.cmd spring-boot:run
```

Frontend:

```powershell
Set-Location frontend
npm ci
npm run dev
```

## Verification commands

Backend:

```powershell
Set-Location backend
.\mvnw.cmd clean verify
```

Frontend:

```powershell
Set-Location frontend
npm ci
npm run lint
npm run build
```

## Documentation

- [Payments and checkout](docs/operations/PAYMENTS-AND-CHECKOUT.md)
- [TLS and encryption](docs/operations/TLS-AND-ENCRYPTION.md)
- [Testing plan](TESTING-PLAN.md)
- [API documentation](docs/api/README.md)
- [OpenAPI specification](docs/api/openapi.yaml)
- [Database architecture](docs/architecture/DATABASE.md)
- [Product architecture](docs/architecture/PRODUCT.md)
- [Semantic HTML and accessibility](docs/architecture/SEMANTIC-HTML.md)
- [Load-test report](docs/performance/LOAD-TEST-REPORT.md)
