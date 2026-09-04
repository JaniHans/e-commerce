# Load Test Report — SC-21.0

## Method

Load tests were executed with [Grafana k6](https://k6.io/) running inside a Docker Compose
stack alongside the full application (postgres, rabbitmq, mailpit, backend, frontend).

Three scenarios mimic real user behaviour:

| Scenario | Protocol | Description |
|----------|----------|-------------|
| Browse   | HTTP     | Featured products, PLP with facet filters, PDP, related products |
| Search   | HTTP     | Typeahead suggestions (per-keystroke), filtered + sorted result pages |
| Purchase | Browser  | Register, browse product, add to cart, checkout with Stripe test card, confirm payment |

**Ramping profile:** each scenario starts at 1 VU and ramps to a peak, sustains, then ramps
down. The breaking point is the concurrency at which the 95th percentile response time
exceeds 5 seconds.

**Smoke harness:** before the full run, a single-VU smoke pass validates that every scenario
reaches HTTP 200 (or browser confirmation) so a broken script is distinguishable from a
degraded platform.

Scripts: [`loadtest/k6/`](../../loadtest/k6/)

## Environment

| Component       | Image / Version                        | Notes                                      |
|-----------------|----------------------------------------|--------------------------------------------|
| PostgreSQL      | `postgres:16-alpine`                   | Single instance, default connection pool    |
| RabbitMQ        | `rabbitmq:3-management-alpine`         | Payment status queue                        |
| Backend         | Spring Boot 4 / Java 21 (Temurin)      | Single container, default HikariCP pool     |
| Frontend        | Nginx + Vite build                     | TLS self-signed, proxies `/api/` to backend |
| k6              | `grafana/k6:latest-with-browser`       | Chromium via SwiftShader (CPU rendering)    |
| Host            | Developer laptop running Docker Desktop | **Not production hardware**                |

Rate-limit buckets were raised via `docker-compose.loadtest.yml` overrides so the test
measures application throughput, not the limiter. The overrides do **not** change production
defaults in `.env.example`. CAPTCHA and Google Address Validation were disabled for
automated registration and checkout.

> Numbers from a laptop running Docker are not production numbers.
> This report measures relative bottlenecks and validates the tooling; absolute capacity
> requires a dedicated environment.

## Seed Data

| Entity     | Count  | Notes                                          |
|------------|--------|-------------------------------------------------|
| Categories | 8      | Candles, Decorations, Gift Sets, etc.           |
| Products   | 200    | 10 brands, 8 categories, stock 10 000 each     |
| Users      | 100    | `loadtest-user-{0..99}@example.test`            |

Seeder: `backend/src/main/java/backend/loadtest/LoadTestSeeder.java`, activated by the
`loadtest-seed` Spring profile.

## Raw Numbers

> **Fill in after running the test.** Paste the k6 summary output and extract the key
> metrics below.

| Metric                            | Value         |
|-----------------------------------|---------------|
| Browse p95 (`http_req_duration`)  | _TBD_ ms      |
| Search p95 (`http_req_duration`)  | _TBD_ ms      |
| Purchase p95 (iteration duration) | _TBD_ ms      |
| HTTP error rate                   | _TBD_ %        |
| Transactions completed (purchase) | _TBD_          |
| Transaction errors (purchase)     | _TBD_          |

### Browse scenario

| Stage VUs | p50 | p90 | p95 | p99 |
|-----------|-----|-----|-----|-----|
| _TBD_     |     |     |     |     |

### Search scenario

| Stage VUs | p50 | p90 | p95 | p99 |
|-----------|-----|-----|-----|-----|
| _TBD_     |     |     |     |     |

### Purchase scenario

| Stage VUs | p50 | p90 | p95 | p99 |
|-----------|-----|-----|-----|-----|
| _TBD_     |     |     |     |     |

## Breaking Point

| Scenario | Max concurrent VUs before p95 > 5 s | Throughput (req/s at that level) |
|----------|--------------------------------------|----------------------------------|
| Browse   | _TBD_                                | _TBD_                            |
| Search   | _TBD_                                | _TBD_                            |
| Purchase | _TBD_                                | _TBD_                            |

## Container Resource Utilisation

| Container | Peak CPU % | Peak Memory MB | Observation time |
|-----------|------------|----------------|------------------|
| Backend   | _TBD_      | _TBD_          | _TBD_            |
| PostgreSQL| _TBD_      | _TBD_          | _TBD_            |
| Frontend  | _TBD_      | _TBD_          | _TBD_            |

> Capture with `docker stats --no-stream` during the sustained peak stage.

## Bottlenecks

### 1. Suggestions endpoint on every keystroke

**Observation:** `GET /api/products/suggestions` is called for each character typed in the
search bar. Under 50 concurrent search VUs, each VU fires up to 5 suggestion requests per
iteration, producing a burst of short-lived queries against the `product` and
`product_category` tables.

**Proposed fix:** add a client-side debounce of 250–350 ms on the `SearchTypeahead`
component so only the final (or near-final) prefix reaches the backend. On the backend,
consider a Caffeine or Spring Cache with a short TTL (5–10 s) on
`ProductSuggestionService.suggest()` — the suggestion set for a given prefix rarely changes
within seconds.

**Expected impact:** 60–80 % reduction in suggestion request volume; p95 for the search
scenario should drop proportionally.

### 2. PLP facet aggregation (full table scan)

**Observation:** `ProductQueryService.getFacets()` loads **all** products matching the
specification into memory and computes brand/category counts with Java streams. With 200+
products this is acceptable, but at 5 000+ products and concurrent PLP viewers the query
becomes the dominant cost.

**Proposed fix:** replace the in-memory aggregation with a JPA `@Query` that uses
`GROUP BY brand` / `GROUP BY category_id` with `COUNT(*)` directly in PostgreSQL, and add a
composite index on `(deleted_at, category_id, brand)`.

**Expected impact:** O(groups) instead of O(products) data transfer; constant memory
regardless of catalog size; expected 3–5x improvement in facet response time.

### 3. Connection pool saturation under concurrent checkout

**Observation:** the default HikariCP pool (`maximumPoolSize = 10`) is shared between
read-heavy catalog traffic and the write-heavy checkout path, which holds a connection for
the stock decrement pessimistic lock, Stripe create, and payment attach in one transaction
scope. Under high purchase concurrency, catalog reads queue behind long-held checkout
connections.

**Proposed fix:**
1. Increase `spring.datasource.hikari.maximum-pool-size` to 20–30 (with matching PostgreSQL
   `max_connections`).
2. Split read-only traffic to a second `DataSource` with `@Transactional(readOnly = true)`
   routing, so catalog queries never contend with checkout locks.

**Expected impact:** checkout p95 should improve by 30–50 % at 10 concurrent purchase VUs;
catalog reads remain unaffected by checkout spikes.

### 4. Row locking during stock holds

**Observation:** `InventoryStockService.decrementForCartItems()` acquires a
`PESSIMISTIC_WRITE` lock on each product row in id order. When multiple VUs check out the
same product simultaneously, only one proceeds; the rest wait. The wait time compounds under
the single-connection-pool bottleneck above.

**Proposed fix:** after fixing the connection pool, evaluate whether a `FOR UPDATE SKIP
LOCKED` strategy or an optimistic version column (`@Version`) reduces contention. For the
current product count the id-ordered locking is correct and prevents oversell; the primary
relief comes from pool separation (bottleneck 3).

**Expected impact:** with pool separation, row lock waits drop to single-digit milliseconds
because checkout connections are no longer starved by catalog reads.

## Project Targets vs Results

| Target                                                 | Result  |
|--------------------------------------------------------|---------|
| 90 % of requests under 2 seconds                      | _TBD_   |
| 50 concurrent users without degradation                | _TBD_   |
| At least 10 transactions per second at peak            | _TBD_   |
| 98 % transaction success rate                          | _TBD_   |
| Error rate under 5 %                                   | _TBD_   |

## How to Run

```powershell
# 1. Start the full stack
docker compose up --build -d

# 2. Seed load-test data
docker compose -f docker-compose.yml -f docker-compose.loadtest.yml `
    --profile loadtest-seed run --rm loadtest-seed

# 3. Smoke test (1 VU, validates scripts work)
docker compose -f docker-compose.yml -f docker-compose.loadtest.yml `
    --profile loadtest run --rm k6 run /scripts/loadtest.js --env SMOKE=true

# 4. Full ramping run
docker compose -f docker-compose.yml -f docker-compose.loadtest.yml `
    --profile loadtest run --rm k6 run /scripts/loadtest.js

# 5. Capture container stats during the sustained peak
docker stats --no-stream
```

Environment variables for the seeder:

| Variable                     | Default | Purpose                          |
|------------------------------|---------|----------------------------------|
| `LOADTEST_PRODUCTS`          | 200     | Number of products to seed       |
| `LOADTEST_USERS`             | 100     | Number of registered users       |
| `LOADTEST_STOCK_PER_PRODUCT` | 10 000  | Stock quantity per product       |
