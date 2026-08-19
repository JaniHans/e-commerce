# TESTING-PLAN — SC-9.1 payments validations

Follows [skills/testing/testing.md](skills/testing/testing.md): API-first MockMvc coverage, then focused Mockito unit tests. Stripe HTTP stays mocked. First Testcontainers PostgreSQL test covers concurrent stock decrement. RabbitMQ Testcontainers is not required; the publisher is mocked or no-op when `app.payments.queue.enabled=false`.

## Requirements gap (FUNCTIONAL-REQUIREMENTS + SC-9.1)

Covered by this branch:

- Structured logging (`logback-spring.xml`, `X-Correlation-Id`, PCI-safe request summary).
- Stock hold on `placeOrder` (pessimistic lock + guarded UPDATE); restore on `pending → cancelled` (`payment_intent.canceled`). Retryable `payment_failed` keeps the order pending. `succeeded` after `cancelled` re-holds stock.
- Guest confirm requires HttpOnly `checkout_guest_order` cookie set at `placeOrder`. JWT on a guest order is allowed when the cookie matches.
- Concurrent oversell prevention (`InventoryOversellTest`, stock=1 → one success, one 409, remaining 0). Same-cart double `placeOrder` is serialized with cart `FOR UPDATE`; the second request sees an empty cart.
- Pending hold expiry worker (`PendingOrderExpiryTask`) cancels stale Stripe PaymentIntents and settles `canceled` after `CHECKOUT_PENDING_TTL`.
- Stripe create runs after the hold transaction commits. Create failure aborts the hold (stock + cart restore).
- `succeeded` after `cancelled` re-holds stock; `InsufficientStockException` is not swallowed (order stays cancelled).
- Stripe webhook signature verification; settlement runs in the webhook request (queue is a follow-up). Duplicate `event.id` still settles (idempotent) and returns 200 without a second publish.
- Typed Stripe object missing falls back to `deserializeUnsafe`; that failure is 500 so Stripe retries.
- Decline mapping: `INSUFFICIENT_FUNDS`, `INVALID_CARD`, `EXPIRED_CARD`; Stripe timeout → `GATEWAY_TIMEOUT` 503; incomplete confirm → `PAYMENT_INCOMPLETE` without cancelling.
- Payment status queue publisher/consumer/DLQ topology; settlement is idempotent for confirm and consume.
- Success and failed-payment emails (AFTER_COMMIT listeners; `!prod` logs, `prod` SMTP).
- Frontend maps Stripe.js `decline_code` and backend `code` to the same copy.

Not in this branch (later):

- Order list/filter/cancel UI (SC-10.0).
- AES-GCM at rest (SC-11.0).
- Frontend automated tests (not present in the repo yet).

## Execution — unit tests

| Class | What is asserted |
| --- | --- |
| `PaymentDeclineMapperTest` | Stripe decline codes map to stable ProblemDetail codes and user messages |
| `StripeExceptionMapperTest` | `ApiConnectionException` → 503 `GATEWAY_TIMEOUT`; `CardException` → 402 `INSUFFICIENT_FUNDS` |
| `OrderPaymentSettlementServiceTest` | Paid applied once; retryable `failed` does not restore; `canceled` restores once; succeeded after cancel re-holds stock |
| `InventoryStockServiceTest` | Guarded decrement 0 rows → 409; decrement/restore use sorted product ids |
| `StripeWebhookServiceTest` | Invalid signature rejected; succeeded event settled+published; duplicate still settles; unsafe deserialize fallback |
| `PaymentStatusConsumerTest` | Consumer delegates to settlement |
| `OrderPaymentFailedEmailListenerTest` | Cancelled event sends failed email; paid event does not |
| `CorrelationIdFilterTest` | Header echo, generated id, overlong header rejected |
| `CheckoutServiceTest` | Place order decrements stock then creates PI; Stripe fail aborts hold and restores cart; confirm succeeded publishes status; decline does not cancel; `canceled` settles and restores cart; guest cookie required; guest+JWT with cookie allowed |
| `PendingOrderExpiryTaskTest` | Stale pending cancels PI; already-succeeded PI settles paid; non-pending skipped |
| `StripePaymentClientImplTest` | Euro amounts convert to Stripe minor units |
| `OrderConfirmationEmailServiceProfileTest` | `!prod` logging bean; `prod` SMTP bean |
| `OrderConfirmationEmailListenerTest` | Paid event sends confirmation mail |

## Execution — API (MockMvc)

| Class | What is asserted |
| --- | --- |
| `StripeWebhookControllerTest` | POST webhook 400 without/invalid signature; 200 with signature |
| `CheckoutControllerTest` | Confirm 402 with `INSUFFICIENT_FUNDS`; place order 503 with `GATEWAY_TIMEOUT`; existing 201/409/422 paths |

## Execution — integration

| Class | What is asserted |
| --- | --- |
| `InventoryOversellTest` | Testcontainers PostgreSQL; two parallel decrements with `stock=1`; one success, one `InsufficientStockException`; final `stock_quantity=0` |

`ADDRESS_VALIDATION_ENABLED=false`, Stripe placeholders, and `app.payments.queue.enabled=false` are set in `src/test/resources/application-test.properties`. Rabbit auto-configuration is excluded on the test profile.

## Coverage target

Aim for 80% on checkout/payment/inventory types (`CheckoutService`, `OrderPaymentSettlementService`, `InventoryStockService`, `StripeWebhookService`, decline mapping). Critical user flow “place order, Stripe confirm, webhook/confirm settlement” is covered at service + controller layers.

## Run

```powershell
cd backend
.\mvnw.cmd test
cd ..\frontend
npm run build
```

Docker: `docker compose up --build` must start postgres, rabbitmq, backend, and frontend with Stripe, webhook, RabbitMQ, and logging env vars from `.env.example`.
