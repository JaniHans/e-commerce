# TESTING-PLAN — SC-9.0 payments infrastructure

Follows [skills/testing/testing.md](skills/testing/testing.md): API-first MockMvc coverage, then focused Mockito unit tests. Stripe HTTP is never called in CI — `StripePaymentClient` is mocked. This branch does not add Testcontainers or frontend Vitest/Playwright (those are not in the current suite).

## Requirements gap (FUNCTIONAL-REQUIREMENTS + SC-9.0)

Covered by this branch:

- Stripe sandbox PaymentIntent create + retrieve (mocked client).
- Payment Element path does not accept PAN/CVV on `CheckoutRequest`.
- Client-side field errors for missing/invalid email, phone, address; payment complete check; network error copy in `checkout/api.ts`.
- Order confirmation email after payment `succeeded` (`!prod` logging bean, `prod` SMTP bean).
- HTTP 402 when Stripe retrieve is not `succeeded`; 503 when Stripe create/retrieve fails.
- Out-of-stock on add/update/merge and at order creation (HTTP 409, stock not decremented).
- Single-page checkout API: `GET`/`POST /api/checkout`, `POST /api/checkout/{orderId}/payments/confirm`.

Not in this branch (SC-9.1 / later):

- Stripe webhooks, Stripe CLI, message queue.
- Dedicated emails for failed payments.
- Insufficient funds / expired card / gateway timeout matrix as automated Stripe test-card cases.
- Stock decrement / overselling.
- Order list/filter/cancel and `GET /api/orders/{id}` (SC-10.0).
- AES-GCM at rest (SC-11.0).
- Frontend automated tests (not present in the repo yet).

## Execution — unit tests

| Class | What is asserted |
| --- | --- |
| `CartServiceTest` | Line totals; merge sums; stock 409 on add/update/merge; no save on stock failure |
| `StockQuantityGuardTest` | Quantity above stock throws; equal stock is allowed |
| `OrderTotalsTest` | `subtotal + shipping = total` |
| `CheckoutServiceTest` | Guest pending order + Stripe PaymentIntent + cart clear and **no** email event; Stripe create failure leaves cart; non-card 422; empty cart 400; Google reject; stock 409; logged-in without profile; country allow-list; GET `paymentCurrency`; confirm `succeeded` → paid + event; confirm idempotent; confirm non-succeeded → 402 |
| `StripePaymentClientImplTest` | Euro amounts convert to Stripe minor units |
| `OrderConfirmationEmailServiceProfileTest` | `!prod` logging bean; `prod` SMTP bean |
| `OrderConfirmationEmailListenerTest` | Paid event sends mail; pending event does not |
| `AddressVerdictEvaluatorTest` | PREMISE/SUB_PREMISE accept; incomplete or ROUTE reject |
| `NoOpFieldEncryptorTest` / `EncryptedStringConverterTest` | Identity round-trip |

## Execution — API (MockMvc)

| Class | What is asserted |
| --- | --- |
| `CartControllerTest` | GET/POST/PATCH/DELETE cart; validation 400; unknown product 404; insufficient stock 409 |
| `CheckoutControllerTest` | GET session 200 + `paymentCurrency` + `Cache-Control: no-store`; POST 201 with `paymentClientSecret`; confirm 200 without secret; 402; Stripe 503; empty cart 400; stock 409; address 422 with `errors`; invalid body 400 |

`ADDRESS_VALIDATION_ENABLED=false` and Stripe placeholder keys are set in `src/test/resources/application-test.properties`. Current checkout tests inject a mock `StripePaymentClient` (no real Stripe key in CI).

## Coverage target

Aim for 80% on checkout/payment types (`CheckoutService`, `StripePaymentClientImpl` amount conversion, order confirmation listener). Critical user flow “place order then confirm payment” is covered at service + controller layers.

## Run

```powershell
cd backend
.\mvnw.cmd test
cd ..\frontend
npm run build
```

Docker: `docker compose up --build` must still start postgres, backend, and frontend with Stripe and order-confirmation env vars from `.env.example`.
