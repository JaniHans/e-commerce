# I Love Shopping

Full-stack B2C web shop: Spring Boot, React, PostgreSQL, RabbitMQ, Stripe, Docker Compose.

## Prerequisites

- [Docker Desktop](https://docs.docker.com/desktop/) or Docker Engine with Compose
- [Stripe CLI](https://docs.stripe.com/stripe-cli) for local payment webhooks

Java 21 and Node 22 are optional (host-only backend/frontend).

## Local setup

```sh
cp .env.example .env
cp .env.example backend/.env
cp frontend/.env.local.example frontend/.env.local
```

Fill values from [`.env.example`](.env.example) and [`frontend/.env.local.example`](frontend/.env.local.example). Do not commit `.env` files.

```sh
mkdir -p certs
docker run --rm -v "$PWD/certs:/certs" alpine:3.20 sh -c "apk add --no-cache openssl && openssl req -x509 -nodes -days 365 -newkey rsa:2048 -keyout /certs/localhost.key -out /certs/localhost.crt -subj '/CN=localhost' -addext 'subjectAltName=DNS:localhost'"
```

```sh
docker compose up --build
```

- Storefront: `https://localhost`
- Health: `http://localhost:8080/actuator/health`
- Mailpit: `http://localhost:8025`
- RabbitMQ: `http://localhost:15672`

Self-signed cert: confirm once in the browser.

```sh
stripe listen --forward-to localhost:8080/api/payments/webhooks/stripe
```

Put the webhook secret in `.env`, then `docker compose restart backend`.

```sh
docker compose down
```

Add `--volumes` only if the local database may be deleted.

## Load test

The catalog must already be in the database. Do not run a product seeder and do not upload CSV as
part of the test. Host `.env` must contain `STRIPE_SECRET_KEY`. Results print in the same terminal.

```sh
# smoke (1 VU × 1 iteration per scenario)
docker compose -f docker-compose.yml -f docker-compose.loadtest.yml --profile loadtest run --rm k6 run /scripts/loadtest.js -e SMOKE=true

# isolation — browse + search (raise VUS: 25 / 50 / 75 / 100)
docker compose -f docker-compose.yml -f docker-compose.loadtest.yml --profile loadtest run --rm k6 run /scripts/capacity.js -e VUS=50 -e DURATION=2m

# isolation — purchase (keep VU low: Stripe + stock)
docker compose -f docker-compose.yml -f docker-compose.loadtest.yml --profile loadtest run --rm k6 run /scripts/loadtest.js -e SCENARIO=purchase -e VUS=5 -e DURATION=2m

# combined peak (~50 VU: browse 30 + search 15 + purchase 5)
docker compose -f docker-compose.yml -f docker-compose.loadtest.yml --profile loadtest run --rm k6 run /scripts/loadtest.js
```

At the combined peak, in another terminal: `docker stats --no-stream`.

Report: [docs/performance/LOAD-TEST-REPORT.md](docs/performance/LOAD-TEST-REPORT.md)

## Optional host development

```sh
docker compose up -d postgres rabbitmq
cd backend
./mvnw spring-boot:run
```

```sh
cd frontend
npm ci
npm run dev
```

## Verification

```sh
cd backend
./mvnw clean verify
```

```sh
cd frontend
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
