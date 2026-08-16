# TESTING-PLAN — SC-8.0 checkout and cart stock

Follows [skills/testing/testing.md](skills/testing/testing.md): API-first MockMvc coverage, then focused Mockito unit tests. This branch does not add Testcontainers or frontend Vitest/Playwright (those are not in the current suite).

## Requirements gap (FUNCTIONAL-REQUIREMENTS + SC-8.0)

Covered by this branch:

- Out-of-stock on add/update/merge and at order creation (HTTP 409, stock not decremented).
- Single-page checkout API: `GET`/`POST /api/checkout`.
- Prefill from `User.email` and optional Profile/Address; empty profile → empty fields, HTTP 201 without writing Profile/address.
- Syntactic country allow-list + Google Address Validation verdict (reject / 503 on outage).
- Order confirmation payload: id, lines, quantities, prices, shipping, total.
- Pending order + pending payment; cart cleared after commit; `OrderPlacedEvent` without PII.
- NoOp field encryption identity (SC-11.0 skeleton).

Not in this branch (documented as planned / later SC):

- Email confirmation and field-level UX copy (SC-8.1).
- Stripe Elements, webhooks, stock decrement (SC-9.x).
- Order list/filter/cancel and `GET /api/orders/{id}` (SC-10.0).
- AES-GCM at rest (SC-11.0).
- Frontend automated tests (not present in the repo yet).

## Execution — unit tests

| Class | What is asserted |
| --- | --- |
| `CartServiceTest` | Line totals; merge sums; stock 409 on add/update/merge; no save on stock failure |
| `StockQuantityGuardTest` | Quantity above stock throws; equal stock is allowed |
| `OrderTotalsTest` | `subtotal + shipping = total` |
| `CheckoutServiceTest` | Guest 201 path: pending order, totals, cart clear, `OrderPlacedEvent`; empty cart 400 and no `customer_order` save; Google reject and no save; stock 409 and no save; logged-in user without profile does not write Profile/address; country allow-list 422 without calling Google; GET prefill email-only |
| `AddressVerdictEvaluatorTest` | PREMISE/SUB_PREMISE accept; incomplete or ROUTE reject |
| `NoOpFieldEncryptorTest` / `EncryptedStringConverterTest` | Identity round-trip |

## Execution — API (MockMvc)

| Class | What is asserted |
| --- | --- |
| `CartControllerTest` | GET/POST/PATCH/DELETE cart; validation 400; unknown product 404; insufficient stock 409 |
| `CheckoutControllerTest` | GET session 200 + `Cache-Control: no-store`; POST 201 pending order; empty cart 400; stock 409; address 422 with `errors`; invalid body 400 |

`ADDRESS_VALIDATION_ENABLED=false` is set in `src/test/resources/application-test.properties` for any future `@ActiveProfiles("test")` Spring context. Current checkout tests inject a mock `AddressValidationService` (no real Maps key in CI).

## Coverage target

Aim for 80% on new checkout/cart-stock types (`CheckoutService`, `CheckoutOrderFactory`, `CartService` stock paths, address verdict, crypto no-op). Critical user flow “place order” is covered at service + controller layers.

## Run

```powershell
cd backend
.\mvnw.cmd test
cd ..\frontend
npm run build
```

Docker: `docker compose up --build` must still start postgres, backend, and frontend with the new checkout env vars from `.env.example`.
