# Load Test Report — SC-21.0

The catalog must already be in the database. Host `.env` must contain `STRIPE_SECRET_KEY`. Results print in the same terminal.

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

## Method

Load tests were executed with [Grafana k6](https://k6.io/) running inside a Docker Compose
stack alongside the full application (postgres, rabbitmq, mailpit, backend, frontend).

Three HTTP scenarios mimic real user behaviour. Purchase does **not** drive Chromium.

| Scenario | Protocol | Description |
|----------|----------|-------------|
| Browse   | HTTP     | Featured products, facets, a second PLP filtered by `brand` or `categoryId`, in-stock PDP, related products |
| Search   | HTTP     | Typeahead suggestions (CSV words: bubble, bosco, vetro, peonia, snow, ginger), filtered + sorted pages |
| Purchase | HTTP     | Register, login, `POST /cart/items`, `POST /checkout`, Stripe sandbox `pm_card_visa` confirm, `POST /checkout/{id}/payments/confirm` |

**Isolation first:** browse+search via `capacity.js` at 25 / 50 / 75 / 100 / 150 VU;
purchase separately at 5 VU. Combined peak was then ~50 concurrent VUs (browse 30 + search 15 +
purchase 5).

**Breaking point:** concurrency at which HTTP `p(95)` exceeds 5 seconds. For browse+search that
was between 100 VU (pass) and 150 VU (fail). Combined 50 VU did not cross the limit.

**Smoke harness:** 1 VU × 1 iteration per scenario before ramping. Smoke paid one order
(transaction success 100 %, HTTP errors 0 %). First-request p95 was high (cold JVM + Stripe);
later warmed runs are the capacity figures.

**Transaction wording:** the project target “≥ 10 transactions per second” is **HTTP request
throughput**. A paid order is a slower, lower-volume path (Stripe sandbox + register/login/cart/
checkout). Both figures are reported.

Scripts: [`loadtest/k6/`](../../loadtest/k6/)

## Environment

| Component       | Image / Version                         | Notes                                       |
|-----------------|-----------------------------------------|---------------------------------------------|
| PostgreSQL      | `postgres:16-alpine`                    | Single instance, default connection pool     |
| RabbitMQ        | `rabbitmq:3-management-alpine`          | Payment status queue                         |
| Backend         | Spring Boot 4 / Java 21 (Temurin)       | Single container, default HikariCP pool      |
| Frontend        | Nginx + Vite build                      | TLS self-signed, proxies `/api/` to backend  |
| k6              | `grafana/k6:latest`                     | HTTP only (no Chromium)                      |
| Host            | Developer laptop running Docker Desktop | **Not production hardware**                 |

Rate-limit buckets were raised via `docker-compose.loadtest.yml` so the test measures application
throughput, not the limiter. CAPTCHA and Google Address Validation were disabled **only** for this
overlay. Production defaults in `.env.example` were not changed.

`STRIPE_SECRET_KEY` is passed from the host `.env` into the k6 container. Card PANs are never sent;
confirm uses Stripe’s test payment method `pm_card_visa`.

> Numbers from a laptop running Docker are not production numbers.
> This report measures relative bottlenecks and validates the tooling; absolute capacity
> requires a dedicated environment.

## Catalog

| Entity     | Count | Notes |
|------------|-------|--------|
| Products   | 31    | Already in the database from earlier CSV (`bulk_upload_csv/candles-bulk.csv` ~26 + `decorations-bulk.csv` ~5). Tests did **not** upload CSV. `GET /products` reported `totalElements: 31`. |
| Stock      | ~21–35 per product | HTTP purchase is fast; high purchase VU empties stock. Exhaustion is a **measured bottleneck**, tagged `inventory_exhausted`, not treated as `http_req_failed`. Combined peak recorded **1** stock miss after isolation had already paid 130 orders. |
| Users      | created per iteration | `k6-buyer-{vu}-{iter}-{ts}@example.test` |

`LoadTestSeeder` (`@Profile("loadtest-seed")`) was **not** activated and is **not** wired in Compose.
No fake 200-product catalog was created.

## Raw Numbers

Combined peak (~50 VU, 6 min ramp + hold). SC-21.0 block from k6:

| Metric | Value |
|--------|-------|
| HTTP p90 (`http_req_duration`) | 234 ms |
| HTTP p95 (`http_req_duration`) | 860 ms |
| Browse iteration p95 | 10238 ms (includes scenario `sleep`) |
| Search iteration p95 | 10429 ms (includes typeahead `sleep`) |
| Purchase iteration p95 | 11208 ms (register + Stripe round trip) |
| HTTP throughput | 50.79 req/s (18382 req in 362 s) |
| Paid orders / s | 0.72 (259 paid in 362 s) |
| HTTP error rate | 0.00 % |
| Transaction success | 100.00 % |
| Transactions completed (paid orders) | 259 |
| Inventory exhausted | 1 |
| Peak concurrent VUs (`vus_max`) | 50 |

Smoke (1 VU × 1 iteration each, cold start): 1 paid order, HTTP errors 0 %, transaction success
100 %. HTTP p95 7925 ms — JVM + Stripe first hit, not the warmed capacity figure.

### Browse + search isolation (`capacity.js`, 2 min)

| VUs | p90 | p95 | req/s | HTTP errors | p95 > 5 s |
|-----|-----|-----|-------|-------------|-----------|
| 25  | 475 ms | 910 ms | 30.69 | 0.00 % | no |
| 50  | 319 ms | 686 ms | 68.86 | 0.00 % | no |
| 75  | 312 ms | 585 ms | 102.79 | 0.00 % | no |
| 100 | 625 ms | 1473 ms | 108.59 | 0.00 % | no |
| 150 | 859 ms | 8029 ms | 129.41 | 0.00 % | **yes** |

Throughput flattened between 75 VU (102.79 req/s) and 100 VU (108.59 req/s) while p95 more than
doubled. At 150 VU p95 crossed 5 s (threshold `http_req_duration` failed). Checks stayed 100 %.

### Purchase isolation (low VU)

| VUs | p90 | p95 | paid orders | inventory exhausted | p95 > 5 s |
|-----|-----|-----|-------------|---------------------|-----------|
| 5   | 1041 ms | 1240 ms | 130 (1.06 orders/s) | 0 | no |

Purchase iteration p95 was 11150 ms. HTTP p95 stayed under 2 s. Transaction success 100 %,
HTTP errors 0 %, 7.44 req/s.

### Combined peak (~50 VU)

| Stage | Browse VU | Search VU | Purchase VU | Notes |
|-------|-----------|-----------|-------------|-------|
| Peak hold | 30 | 15 | 5 | After isolation. HTTP p95 860 ms. 259 paid orders. 1 inventory miss. |

## Breaking Point

| Scenario | Max concurrent VUs before p95 > 5 s | Throughput (req/s at that level) |
|----------|--------------------------------------|----------------------------------|
| Browse + search (capacity) | **100** (last pass; 150 failed) | 108.59 at 100 VU |
| Purchase | Did not exceed 5 s at 5 VU | 7.44 HTTP req/s; 1.06 paid orders/s |
| Combined ~50 VU | Did not exceed 5 s at 50 VU | 50.79 |

Expected throughput at the 50-VU **target** (this laptop): about **50 HTTP req/s** at peak hold,
and about **0.7 paid orders/s** with Stripe sandbox. Typical storefront traffic is well below this
combined profile. The 50-VU mix is the designed peak, not a production SLA.

Browse+search **saturation** starts after 75 VU (p95 585 → 1473 ms at 100 VU, req/s almost flat).
The 5-second **hard break** is between 100 and 150 concurrent catalog VUs.

## Container Resource Utilisation

Captured with `docker stats --no-stream` during the combined peak hold (second and third samples;
the first sample after attach is not used).

| Container | Peak CPU % | Peak Memory | Observation time |
|-----------|------------|-------------|------------------|
| Backend   | 246.59 %   | 1.13 GiB (7.3 %) | Combined peak hold |
| PostgreSQL| 53.14 %    | 113 MiB (0.7 %) | Combined peak hold |
| RabbitMQ  | 132.84 %   | 207 MiB (1.3 %) | Combined peak hold |
| Frontend  | 0.00 %     | 9 MiB (0.06 %) | Combined peak hold (HTTP tests do not hit Nginx) |
| k6        | 61.63 %    | 53 MiB (0.3 %) | Combined peak hold |

**90 % CPU / memory:** memory never approached 90 % of the 15.55 GiB Docker limit. **Backend CPU
exceeded 90 % of a single core at the ~50 VU combined peak** (samples 220–247 %). RabbitMQ also
exceeded 90 % (96–133 %) while purchase VUs published payment status. PostgreSQL stayed near 50 %
CPU. This laptop already saturates the backend JVM at the designed 50-VU mix; the 5 s HTTP p95
limit is still met.

## Bottlenecks

Named candidates from the design, confirmed or not by this run. **No application code was changed.**

### 1. Suggestions endpoint on every keystroke

**Observation:** search VUs call `GET /api/products/suggestions` once per prefix character (up to
five times per iteration). Isolation at 75 VU still had HTTP p95 585 ms and 103 req/s. At 100 VU
throughput flattened (109 req/s) and p95 rose to 1473 ms. At 150 VU p95 was 8029 ms. Combined
search iteration p95 (10429 ms) is dominated by script `sleep`, not HTTP.

**Confirmed at this catalog size?** Not as the 50-VU failure mode — combined HTTP p95 was 860 ms.
**Confirmed as a scale cliff:** browse+search mix breaks between 100 and 150 VU on this host, and
suggestions are a large share of search HTTP volume.

**Proposed fix (not implemented):** client debounce 250–350 ms on typeahead; short-TTL cache on
`ProductSuggestionService.suggest()`.

**Expected impact:** fewer suggestion bursts; should delay the 100–150 VU cliff.

### 2. PLP facet aggregation (full table scan)

**Observation:** `ProductQueryService.getFacets()` (lines 110–119) loads matching rows into memory
and aggregates with streams. The live catalog is **31** products, so the in-memory scan stayed cheap
(capacity p95 under 1 s through 75 VU).

**Confirmed at 31 SKUs?** No — facets were not the measured break. **Confirmed as a future risk:**
the code path is still O(products). At thousands of SKUs this becomes the dominant PLP cost.

**Proposed fix (not implemented):** SQL `GROUP BY brand` / `GROUP BY category_id` plus a composite
index on `(deleted_at, category_id, brand)`.

**Expected impact:** O(groups) instead of O(products) once the catalog grows.

### 3. Hikari pool + checkout

**Observation:** default Hikari `maximumPoolSize = 10` is shared by catalog reads and checkout
writes. Purchase isolation at 5 VU paid 130 orders with HTTP p95 1240 ms and 100 % success.
Combined 50 VU (5 purchase + 45 catalog) paid 259 orders with HTTP p95 860 ms. Backend CPU was
the scarce resource (220–247 %), not an obvious pool-wait signature in the HTTP error rate
(0 %).

**Confirmed at 5 purchase VU?** Pool saturation was **not** the breaking constraint. Catalog and
checkout coexisted at the designed peak.

**Proposed fix (not implemented):** raise pool to 20–30 with matching PostgreSQL `max_connections`,
or split a read-only DataSource — still the right next step if purchase VU is raised or checkout
p95 grows.

**Expected impact:** headroom when purchase concurrency exceeds the current 5 VU cap.

### 4. CSV stock row locks

**Observation:** `InventoryStockService.decrementForCartItems()` takes `PESSIMISTIC_WRITE` in id
order. Isolation paid 130 units with **0** `inventory_exhausted`. Combined peak then recorded **1**
stock miss. HTTP 409 was tagged and excluded from `http_req_failed`.

**Confirmed:** stock exhaustion is a real measured bottleneck on a ~31-SKU, ~21–35-unit CSV
catalog, not a script defect. Row-lock waits did not show up as HTTP errors at 5 purchase VU.

**Proposed fix (not implemented):** after any pool relief, evaluate `SKIP LOCKED` or `@Version`.
Do not treat stock-out as a harness bug; keep purchase VU low or restock between runs.

**Expected impact:** fewer 409s only if stock or concurrency policy changes; locking remains
correct against oversell.

## Project Targets vs Results

| Target | Result |
|--------|--------|
| 90 % of requests under 2 seconds | **Met** — combined p90 234 ms |
| 50 concurrent users without degradation | **Met** vs 5 s p95 (860 ms at 50 VU). First catalog degradation at 100 VU; hard break at 150 VU. |
| At least 10 HTTP transactions per second at peak | **Met** — 50.79 req/s combined; 68.86 req/s at isolated 50 VU |
| 98 % paid-order success rate (when stock remains) | **Met** — 100 % (259/259 combined; 130/130 isolation). 1 inventory miss not counted as a failed paid transaction. |
| Error rate under 5 % | **Met** — 0.00 % HTTP errors on smoke, isolation, and combined |

Paid-order throughput (0.72–1.06 orders/s) is **below** 10/s by design: that target is HTTP
transactions, not Stripe-confirmed checkouts.

## How to Run

Catalog must already be in the database. Do not activate `loadtest-seed`. Do not upload CSV as part
of this run. Host `.env` must contain `STRIPE_SECRET_KEY`.

```sh
docker compose up --build -d

# smoke
docker compose -f docker-compose.yml -f docker-compose.loadtest.yml --profile loadtest run --rm k6 run /scripts/loadtest.js -e SMOKE=true

# isolation — browse + search ladder
docker compose -f docker-compose.yml -f docker-compose.loadtest.yml --profile loadtest run --rm k6 run /scripts/capacity.js -e VUS=25 -e DURATION=2m
docker compose -f docker-compose.yml -f docker-compose.loadtest.yml --profile loadtest run --rm k6 run /scripts/capacity.js -e VUS=50 -e DURATION=2m
docker compose -f docker-compose.yml -f docker-compose.loadtest.yml --profile loadtest run --rm k6 run /scripts/capacity.js -e VUS=75 -e DURATION=2m
docker compose -f docker-compose.yml -f docker-compose.loadtest.yml --profile loadtest run --rm k6 run /scripts/capacity.js -e VUS=100 -e DURATION=2m

# isolation — purchase (keep VU low)
docker compose -f docker-compose.yml -f docker-compose.loadtest.yml --profile loadtest run --rm k6 run /scripts/loadtest.js -e SCENARIO=purchase -e VUS=5 -e DURATION=2m

# combined peak ~50 VU — SC-21.0 block prints in this terminal
docker compose -f docker-compose.yml -f docker-compose.loadtest.yml --profile loadtest run --rm k6 run /scripts/loadtest.js
```

At the combined peak hold, in another terminal: `docker stats --no-stream`.
